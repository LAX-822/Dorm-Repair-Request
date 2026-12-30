<!--
  【代码分类】前端界面与交互实现（通用组件）—— 成员 4 负责
  【核心功能】DormCare 系统品牌矢量徽标（SVG）组件，支持按尺寸复用。
-->
<script setup>
defineProps({
  size: {
    type: [Number, String],
    default: 44,
  },
})
</script>

<template>
  <svg
    :width="size"
    :height="size"
    viewBox="0 0 48 48"
    fill="none"
    xmlns="http://www.w3.org/2000/svg"
    aria-hidden="true"
    focusable="false"
  >
    <rect width="48" height="48" rx="14" fill="#F2B45A" />
    <path
      d="M11 23.5 24 12l13 11.5"
      stroke="#0C2A34"
      stroke-width="3.2"
      stroke-linecap="round"
      stroke-linejoin="round"
    />
    <path
      d="M15.5 21.5v14h17v-14"
      stroke="#0C2A34"
      stroke-width="3.2"
      stroke-linecap="round"
      stroke-linejoin="round"
    />
    <rect x="21" y="26.5" width="6" height="9" rx="1.6" fill="#0C2A34" />
  </svg>
</template>
