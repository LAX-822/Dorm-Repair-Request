package com.dormrepair.service;

import com.dormrepair.dto.RepairSuggestion;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 【代码分类】后端核心业务与智能服务层（单元测试）—— 成员 3 负责
 * 【核心功能】验证 OpenAI 兼容大模型调用、<think> 标签清洗及离线规则引擎降级兜底逻辑。
 */
class LlmAssistantServiceTest {
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void callsOpenAiCompatibleEndpointAndParsesStructuredJsonWithReasoningTags() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/chat/completions", exchange -> {
            String mockBody = """
                    {
                      "choices": [
                        {
                          "message": {
                            "content": "<think>分析故障原因...</think>\\n```json\\n{\\"title\\":\\"卫生间插座打火跳闸\\",\\"category\\":\\"水电\\",\\"urgency\\":\\"HIGH\\",\\"description\\":\\"卫生间洗手台旁插座插电后出现打火并引发寝室空气开关跳闸，现已停止使用。\\",\\"troubleshootingTip\\":\\"请勿再次合闸或湿手触碰插座，保持干燥等待电工上门。\\"}\\n```"
                          }
                        }
                      ]
                    }
                    """;
            byte[] bytes = mockBody.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json; charset=UTF-8");
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        });
        server.start();
        try {
            int port = server.getAddress().getPort();
            LlmAssistantService service = new LlmAssistantService(
                    objectMapper,
                    true,
                    "http://127.0.0.1:" + port + "/v1",
                    "",
                    "deepseek-r1:7b",
                    3000,
                    (Path) null
            );

            RepairSuggestion suggestion = service.suggest(
                    "",
                    "卫生间插座插吹风机突然冒火花跳闸了",
                    List.of("水电", "家具", "门窗", "网络", "其他")
            );

            assertEquals("LLM", suggestion.getSource());
            assertEquals("deepseek-r1:7b", suggestion.getModel());
            assertEquals("卫生间插座打火跳闸", suggestion.getTitle());
            assertEquals("水电", suggestion.getCategory());
            assertEquals("HIGH", suggestion.getUrgency());
            assertTrue(suggestion.getTroubleshootingTip().contains("触碰"));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void gracefullyFallsBackToLocalRuleEngineWhenRemoteKeyMissingOrEndpointFails(@TempDir Path tempDir) throws Exception {
        // 1. 远程地址未配 API Key 时直接快速降级，不阻塞报错
        LlmAssistantService noKeyService = new LlmAssistantService(
                objectMapper,
                true,
                "https://api.deepseek.com/v1",
                "",
                "deepseek-chat",
                3000,
                (Path) null
        );
        RepairSuggestion fallback = noKeyService.suggest(
                "",
                "寝室墙上网口插上网线完全没信号断网了",
                List.of("水电", "家具", "门窗", "网络", "其他")
        );
        assertEquals("RULE_FALLBACK", fallback.getSource());
        assertEquals("网络", fallback.getCategory());
        assertFalse(fallback.getTitle().isBlank());
        assertTrue(fallback.getDescription().endsWith("。"));

        // 2. 支持通过 .local/llm-config.json 动态覆盖配置并在服务端 500 时安全降级
        HttpServer errorServer = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        errorServer.createContext("/v1/chat/completions", exchange -> {
            exchange.sendResponseHeaders(500, -1);
            exchange.close();
        });
        errorServer.start();
        try {
            Path cfgFile = tempDir.resolve("llm-config.json");
            Files.writeString(cfgFile, """
                    {
                      "enabled": true,
                      "baseUrl": "http://127.0.0.1:%d/v1",
                      "apiKey": "sk-test",
                      "model": "qwen-plus"
                    }
                    """.formatted(errorServer.getAddress().getPort()), StandardCharsets.UTF_8);

            LlmAssistantService failingService = new LlmAssistantService(
                    objectMapper, false, "", "", "none", 2000, cfgFile
            );
            RepairSuggestion leakFallback = failingService.suggest(
                    "插座漏电跳闸",
                    "插头一插就跳闸断电",
                    List.of("水电", "家具", "门窗", "网络", "其他")
            );
            assertEquals("RULE_FALLBACK", leakFallback.getSource());
            assertEquals("水电", leakFallback.getCategory());
            assertEquals("HIGH", leakFallback.getUrgency());
        } finally {
            errorServer.stop(0);
        }
    }
}
