<template>
  <svg
    :class="['brand-logo-svg', `brand-logo--${variant}`]"
    :viewBox="variant === 'dark-badge' ? '16 14 208 208' : '26 22 188 188'"
    fill="none"
    xmlns="http://www.w3.org/2000/svg"
    role="img"
    aria-label="OpenPIS 云轨牡丹 · 盾构旋花徽"
  >
    <defs>
      <mask :id="maskId">
        <rect width="240" height="240" fill="white" />
        <!-- 同心隧道衬砌圆弧隙 -->
        <path d="M 65 170 L 65 114 A 55 55 0 0 1 175 114 L 175 170" fill="none" stroke="black" stroke-width="8" />
        <!-- 左右对称水平速度切口 -->
        <rect x="38" y="114" width="28" height="6.5" fill="black" />
        <rect x="174" y="114" width="28" height="6.5" fill="black" />
        <!-- 门洞留白拱门 -->
        <path d="M 88 137 L 88 114 A 32 32 0 0 1 152 114 L 152 137 Z" fill="black" />
        <!-- 底部三道收敛透视轨道切分 -->
        <polygon points="89,134 93,139 40,175 40,165" fill="black" />
        <polygon points="151,134 147,139 200,175 200,165" fill="black" />
        <polygon points="107,135 111.5,135 86,202 78,202" fill="black" />
        <polygon points="128.5,135 133,135 162,202 154,202" fill="black" />
      </mask>

      <path
        :id="petalId"
        d="M 114.6 97.5 C 110.5 91.5, 114.0 84.5, 120.8 89.2 C 127.5 84.2, 134.8 89.5, 131.5 96.1 C 129.8 99.4, 125.5 102.0, 120.7 102.8"
      />
    </defs>

    <!-- 深色徽章底衬（仅 dark-badge 模式启用） -->
    <rect
      v-if="variant === 'dark-badge'"
      x="16"
      y="14"
      width="208"
      height="208"
      rx="34"
      fill="#0B1220"
      stroke="rgba(148, 163, 184, 0.24)"
      stroke-width="3"
    />

    <!-- 平底盾构拱门外部骨架 -->
    <path
      class="brand-arch"
      d="M 42 114 A 78 78 0 0 1 198 114 L 198 186 Q 198 198 186 198 L 54 198 Q 42 198 42 186 Z"
      :mask="`url(#${maskId})`"
    />

    <!-- 五瓣旋转中空线描牡丹 -->
    <g
      class="brand-peony"
      fill="none"
      stroke-width="3.6"
      stroke-linecap="round"
      stroke-linejoin="round"
    >
      <use :href="`#${petalId}`" transform="rotate(0 120 108)" />
      <use :href="`#${petalId}`" transform="rotate(72 120 108)" />
      <use :href="`#${petalId}`" transform="rotate(144 120 108)" />
      <use :href="`#${petalId}`" transform="rotate(216 120 108)" />
      <use :href="`#${petalId}`" transform="rotate(288 120 108)" />
    </g>
  </svg>
</template>

<script setup lang="ts">
import { useId } from 'vue'

withDefaults(
  defineProps<{
    variant?: 'auto' | 'light' | 'dark' | 'dark-badge'
  }>(),
  {
    variant: 'auto'
  }
)

const uid = useId()
const maskId = `pis-arch-mask-${uid}`
const petalId = `pis-peony-petal-${uid}`
</script>

<style scoped>
.brand-logo-svg {
  display: block;
}

.brand-arch {
  fill: #0e2a5c;
  transition: fill 0.2s ease;
}

.brand-peony {
  stroke: #b01c52;
  transition: stroke 0.2s ease;
}

.brand-logo--dark .brand-arch,
.brand-logo--dark-badge .brand-arch {
  fill: #f8fafc;
}

.brand-logo--dark .brand-peony,
.brand-logo--dark-badge .brand-peony {
  stroke: #e13b75;
}

:global(html.dark) .brand-logo--auto .brand-arch {
  fill: #f8fafc;
}

:global(html.dark) .brand-logo--auto .brand-peony {
  stroke: #e13b75;
}
</style>
