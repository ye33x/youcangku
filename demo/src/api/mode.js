import { ref } from 'vue'

/**
 * 数据源模式：
 *   real —— 调用 Spring Boot 后端真实接口
 *   mock —— 使用本地假数据（演示/断网时用）
 * 选择会记在 localStorage，刷新后保持。
 */
const KEY = 'ygc-api-mode'
const saved = localStorage.getItem(KEY)

export const apiMode = ref(saved === 'mock' ? 'mock' : 'real')

export const isReal = () => apiMode.value === 'real'

export function setApiMode(mode) {
  apiMode.value = mode
  localStorage.setItem(KEY, mode)
}
