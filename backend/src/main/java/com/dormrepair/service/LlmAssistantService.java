package com.dormrepair.service;

import com.dormrepair.dto.RepairSuggestion;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 【代码分类】后端核心业务与智能服务层
 * 【核心功能】大模型智能报修辅助服务（兼容 OpenAI Chat Completions 协议：DeepSeek / 通义千问 / 智谱 GLM / 硅基流动 / 本地 Ollama）。
 * 当未配置远程 API Key、本地 Ollama 未启动或网络超时异常时，自动无感降级至本地规则引擎兜底。
 */
@Service
public class LlmAssistantService {
    private static final Logger log = LoggerFactory.getLogger(LlmAssistantService.class);

    private final ObjectMapper objectMapper;
    private final boolean enabled;
    private final String baseUrl;
    private final String apiKey;
    private final String model;
    private final int timeoutMs;
    private final Path localConfigPath;

    @Autowired
    public LlmAssistantService(
            ObjectMapper objectMapper,
            @Value("${app.llm.enabled:true}") boolean enabled,
            @Value("${app.llm.base-url:http://127.0.0.1:11434/v1}") String baseUrl,
            @Value("${app.llm.api-key:}") String apiKey,
            @Value("${app.llm.model:qwen2.5:7b}") String model,
            @Value("${app.llm.timeout-ms:8000}") int timeoutMs,
            @Value("${app.llm.local-config-path:../.local/llm-config.json}") String localConfigPath) {
        this(objectMapper, enabled, baseUrl, apiKey, model, timeoutMs,
                localConfigPath == null || localConfigPath.isBlank() ? null : Path.of(localConfigPath));
    }

    public LlmAssistantService(ObjectMapper objectMapper,
                               boolean enabled,
                               String baseUrl,
                               String apiKey,
                               String model,
                               int timeoutMs,
                               Path localConfigPath) {
        this.objectMapper = objectMapper != null ? objectMapper : new ObjectMapper();
        this.enabled = enabled;
        this.baseUrl = baseUrl == null ? "" : baseUrl.trim();
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.model = (model == null || model.isBlank()) ? "qwen2.5:7b" : model.trim();
        this.timeoutMs = Math.max(1000, Math.min(timeoutMs, 30000));
        this.localConfigPath = localConfigPath;
    }

    public static LlmAssistantService offlineFallbackOnly() {
        return new LlmAssistantService(new ObjectMapper(), false, "", "", "local-rule-engine", 2000, (Path) null);
    }

    /**
     * 智能报修诊断主入口：优先调用已配置的 OpenAI 兼容大模型生成结构化建议；
     * 若未配置密钥、超时或响应解析失败，则自动无感降级到本地规则引擎。
     */
    public RepairSuggestion suggest(String title, String description, List<String> enabledCategories) {
        List<String> validCategories = (enabledCategories == null || enabledCategories.isEmpty())
                ? List.of("水电", "家具", "门窗", "网络", "其他")
                : enabledCategories;
        RepairSuggestion fallback = buildRuleFallback(title, description, validCategories);

        EffectiveConfig cfg = resolveEffectiveConfig();
        if (!cfg.enabled || cfg.baseUrl.isBlank()) {
            return fallback;
        }
        boolean isLocalEndpoint = isLocalHost(cfg.baseUrl);
        if (!isLocalEndpoint && cfg.apiKey.isBlank()) {
            return fallback;
        }

        try {
            RepairSuggestion llmResult = callChatCompletions(cfg, title, description, validCategories, fallback);
            if (llmResult != null) {
                return llmResult;
            }
        } catch (Exception ex) {
            log.info("大模型智能辅助调用未就绪，已自动降级为本地规则引擎: {}", ex.getMessage());
        }
        return fallback;
    }

    private RepairSuggestion callChatCompletions(EffectiveConfig cfg,
                                                 String title,
                                                 String description,
                                                 List<String> validCategories,
                                                 RepairSuggestion fallback) throws Exception {
        String endpoint = buildCompletionsUrl(cfg.baseUrl);
        String categoriesText = String.join("、", validCategories);
        String systemPrompt = "你是高校学生宿舍报修系统 DormCare 的智能诊断助手。"
                + "请根据学生输入的报修标题或故障描述，完成故障分类、紧急程度评估、标题提炼、描述润色与现场安全应急提示。"
                + "必须严格只输出一个 JSON 对象，不要输出任何额外解释文字，字段如下："
                + "{\"title\":\"简明规范的报修标题（不超过25字）\","
                + "\"category\":\"必须严格从[" + categoriesText + "]中选择最匹配的一项\","
                + "\"urgency\":\"必须从[LOW,NORMAL,HIGH]中选择一项（漏电/跳闸/冒烟/爆管/严重漏水/门锁反锁无法进出选HIGH，一般轻微松动选LOW，其余选NORMAL）\","
                + "\"description\":\"忠实于学生原意、条理清晰的故障描述（禁止编造学生未提及的房间号或虚假细节，不超过200字）\","
                + "\"troubleshootingTip\":\"给学生的现场安全注意事项或初步应急建议（不超过80字）\"}";

        String userPrompt = "学生填写的报修标题：" + (title == null || title.isBlank() ? "（未填写）" : title.trim())
                + "\n学生填写的故障描述：" + (description == null || description.isBlank() ? "（未填写）" : description.trim());

        Map<String, Object> requestBody = new LinkedHashMap<>();
        requestBody.put("model", cfg.model);
        requestBody.put("temperature", 0.2);
        requestBody.put("stream", false);
        requestBody.put("messages", List.of(
                Map.of("role", "system", "content", systemPrompt),
                Map.of("role", "user", "content", userPrompt)
        ));

        String payload = objectMapper.writeValueAsString(requestBody);
        int effectiveTimeout = isLocalHost(cfg.baseUrl) ? Math.min(cfg.timeoutMs, 5000) : cfg.timeoutMs;

        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(Math.min(2000, effectiveTimeout)))
                .build();

        HttpRequest.Builder reqBuilder = HttpRequest.newBuilder()
                .uri(URI.create(endpoint))
                .timeout(Duration.ofMillis(effectiveTimeout))
                .header("Content-Type", "application/json; charset=UTF-8")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(payload, StandardCharsets.UTF_8));

        if (!cfg.apiKey.isBlank()) {
            reqBuilder.header("Authorization", "Bearer " + cfg.apiKey);
        }

        HttpResponse<String> response = client.send(reqBuilder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IllegalStateException("HTTP " + response.statusCode());
        }

        JsonNode root = objectMapper.readTree(response.body());
        String content = extractMessageContent(root);
        if (content == null || content.isBlank()) {
            return null;
        }

        String cleanedJson = extractJsonObject(content);
        if (cleanedJson == null) {
            return null;
        }

        JsonNode parsed = objectMapper.readTree(cleanedJson);
        String rawCategory = textOrEmpty(parsed, "category");
        String resolvedCategory = validCategories.contains(rawCategory) ? rawCategory : fallback.getCategory();

        String rawUrgency = textOrEmpty(parsed, "urgency").toUpperCase(Locale.ROOT);
        String resolvedUrgency = List.of("LOW", "NORMAL", "HIGH").contains(rawUrgency) ? rawUrgency : fallback.getUrgency();

        String resolvedTitle = truncate(textOrEmpty(parsed, "title"), 100);
        if (resolvedTitle.isBlank()) {
            resolvedTitle = fallback.getTitle();
        }

        String resolvedDesc = truncate(textOrEmpty(parsed, "description"), 1000);
        if (resolvedDesc.isBlank()) {
            resolvedDesc = fallback.getDescription();
        }

        String resolvedTip = truncate(textOrEmpty(parsed, "troubleshootingTip"), 200);
        if (resolvedTip.isBlank()) {
            resolvedTip = fallback.getTroubleshootingTip();
        }

        return new RepairSuggestion(
                resolvedTitle,
                resolvedCategory,
                resolvedUrgency,
                resolvedDesc,
                resolvedTip,
                "LLM",
                cfg.model
        );
    }

    /** 离线规则引擎兜底实现：按故障关键词匹配推荐分类、紧急度（含涉水涉电高危预警）与排查建议 */
    public RepairSuggestion buildRuleFallback(String title, String description, List<String> validCategories) {
        String safeTitle = title == null ? "" : title.trim();
        String safeDesc = description == null ? "" : description.trim();
        String text = (safeTitle + " " + safeDesc).toLowerCase(Locale.ROOT);

        String preferredCategory;
        String tip;
        if (containsAny(text, "网络", "wifi", "路由", "宽带", "信号", "网口", "断网", "上网")) {
            preferredCategory = "网络";
            tip = "建议先检查墙面网口水晶头是否插紧、交换机或路由器指示灯是否常亮，切勿自行拆解弱电面板。";
        } else if (containsAny(text, "漏水", "漏电", "断电", "停电", "跳闸", "火花", "冒烟", "水管", "水龙头", "插座", "灯", "电", "马桶", "下水")) {
            preferredCategory = "水电";
            if (containsAny(text, "漏电", "跳闸", "火花", "冒烟", "短路")) {
                tip = "涉及用电安全隐患，请立即停止使用故障插座或电器，切勿湿手触碰开关，必要时先断开寝室分闸等待维修员处理。";
            } else if (containsAny(text, "漏水", "爆管", "喷水", "渗水")) {
                tip = "请先尝试顺时针关闭水龙头或角阀止水，并将周边插线板与电子设备移至干燥高处。";
            } else {
                tip = "请保持故障现场干燥通风，勿自行拆卸灯具或强电线路，等待维修师傅上门检修。";
            }
        } else if (containsAny(text, "门", "窗", "锁", "把手", "合页", "玻璃", "纱窗")) {
            preferredCategory = "门窗";
            tip = "若门窗松动或玻璃破损，请避免用力推拉并远离窗边，防止夹手或高空坠物风险。";
        } else if (containsAny(text, "床", "桌", "椅", "柜", "家具", "抽屉", "护栏", "梯子")) {
            preferredCategory = "家具";
            tip = "上铺护栏、爬梯或桌椅部件松动期间请暂停承重使用，避免摇晃倾倒造成磕碰。";
        } else {
            preferredCategory = "其他";
            tip = "建议补充上传清晰的故障部位实拍图片，并保持联系电话畅通，以便维修师傅备齐工具上门。";
        }

        String category = validCategories.contains(preferredCategory)
                ? preferredCategory
                : validCategories.get(0);

        String urgency = "NORMAL";
        if (containsAny(text, "漏电", "跳闸", "火花", "冒烟", "短路", "爆管", "大量漏水", "停水", "停电", "断电", "反锁", "进不去", "打不开门", "玻璃碎")) {
            urgency = "HIGH";
        } else if (containsAny(text, "轻微", "异响", "掉漆", "有点松", "不太顺畅")) {
            urgency = "LOW";
        }

        String generatedTitle = safeTitle;
        if (generatedTitle.isEmpty() && !safeDesc.isEmpty()) {
            String compact = safeDesc.replaceAll("[\\t\\r\\n]+", " ").replaceAll("\\s{2,}", " ").trim();
            int punctIdx = findFirstPunctuation(compact);
            String clause = punctIdx > 0 ? compact.substring(0, punctIdx) : compact;
            generatedTitle = clause.length() > 22 ? clause.substring(0, 22) : clause;
        }

        String baseDesc = safeDesc.isEmpty() ? safeTitle : safeDesc;
        String optimized = baseDesc
                .replaceAll("[\\t\\r\\n]+", " ")
                .replaceAll("\\s{2,}", " ")
                .trim();
        if (!optimized.isEmpty() && !optimized.matches(".*[。！？!?]$")) {
            optimized += "。";
        }

        return new RepairSuggestion(
                generatedTitle,
                category,
                urgency,
                optimized,
                tip,
                "RULE_FALLBACK",
                "local-rule-engine"
        );
    }

    private EffectiveConfig resolveEffectiveConfig() {
        EffectiveConfig cfg = new EffectiveConfig(this.enabled, this.baseUrl, this.apiKey, this.model, this.timeoutMs);
        if (localConfigPath == null || !Files.isRegularFile(localConfigPath)) {
            return cfg;
        }
        try {
            JsonNode node = objectMapper.readTree(Files.readString(localConfigPath, StandardCharsets.UTF_8));
            if (node.has("enabled")) cfg.enabled = node.get("enabled").asBoolean(cfg.enabled);
            if (node.hasNonNull("baseUrl") && !node.get("baseUrl").asText().isBlank()) {
                cfg.baseUrl = node.get("baseUrl").asText().trim();
            }
            if (node.hasNonNull("apiKey") && !node.get("apiKey").asText().isBlank()) {
                cfg.apiKey = node.get("apiKey").asText().trim();
            }
            if (node.hasNonNull("model") && !node.get("model").asText().isBlank()) {
                cfg.model = node.get("model").asText().trim();
            }
            if (node.hasNonNull("timeoutMs")) {
                cfg.timeoutMs = Math.max(1000, Math.min(node.get("timeoutMs").asInt(cfg.timeoutMs), 30000));
            }
        } catch (Exception ex) {
            log.warn("读取本地大模型配置文件 {} 失败，已使用默认配置: {}", localConfigPath, ex.getMessage());
        }
        return cfg;
    }

    private static String buildCompletionsUrl(String rawBaseUrl) {
        String trimmed = rawBaseUrl.trim();
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        if (trimmed.endsWith("/chat/completions")) {
            return trimmed;
        }
        return trimmed + "/chat/completions";
    }

    private static boolean isLocalHost(String url) {
        try {
            String host = URI.create(url).getHost();
            if (host == null) return false;
            String lower = host.toLowerCase(Locale.ROOT);
            return "localhost".equals(lower) || "127.0.0.1".equals(lower) || "::1".equals(lower);
        } catch (Exception ex) {
            return false;
        }
    }

    private static String extractMessageContent(JsonNode root) {
        JsonNode choices = root.path("choices");
        if (choices.isArray() && !choices.isEmpty()) {
            String msg = choices.get(0).path("message").path("content").asText(null);
            if (msg != null) return msg;
        }
        JsonNode ollamaMessage = root.path("message").path("content");
        if (ollamaMessage.isTextual()) {
            return ollamaMessage.asText();
        }
        return null;
    }

    static String extractJsonObject(String raw) {
        if (raw == null) return null;
        // 兼容 DeepSeek-R1 / QwQ 等推理模型的 <think>...</think> 标签以及 Markdown 代码块
        String stripped = raw.replaceAll("(?s)<think>.*?</think>", "").trim();
        int start = stripped.indexOf('{');
        int end = stripped.lastIndexOf('}');
        if (start < 0 || end <= start) {
            return null;
        }
        return stripped.substring(start, end + 1);
    }

    private static String textOrEmpty(JsonNode node, String field) {
        JsonNode v = node.get(field);
        return (v != null && v.isTextual()) ? v.asText().trim() : "";
    }

    private static String truncate(String value, int maxLen) {
        if (value == null) return "";
        return value.length() <= maxLen ? value : value.substring(0, maxLen);
    }

    private static int findFirstPunctuation(String text) {
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if ("，。；！？,.;!?".indexOf(c) >= 0) {
                return i;
            }
        }
        return -1;
    }

    private static boolean containsAny(String text, String... keywords) {
        for (String keyword : keywords) {
            if (text.contains(keyword)) return true;
        }
        return false;
    }

    private static final class EffectiveConfig {
        boolean enabled;
        String baseUrl;
        String apiKey;
        String model;
        int timeoutMs;

        EffectiveConfig(boolean enabled, String baseUrl, String apiKey, String model, int timeoutMs) {
            this.enabled = enabled;
            this.baseUrl = baseUrl;
            this.apiKey = apiKey;
            this.model = model;
            this.timeoutMs = timeoutMs;
        }
    }
}
