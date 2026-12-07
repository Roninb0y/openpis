import { defineStore } from 'pinia'
import { ref } from 'vue'

export type ThemeMode = 'light' | 'dark'

const THEME_KEY = 'openpis_theme'

export const useThemeStore = defineStore('theme', () => {
  const mode = ref<ThemeMode>((localStorage.getItem(THEME_KEY) as ThemeMode) || 'light')

  const applyTheme = (target: ThemeMode) => {
    document.documentElement.classList.toggle('dark', target === 'dark')
  }

  const initTheme = () => {
    applyTheme(mode.value)
  }

  const toggleTheme = () => {
    mode.value = mode.value === 'light' ? 'dark' : 'light'
    localStorage.setItem(THEME_KEY, mode.value)
    applyTheme(mode.value)
  }

  const setTheme = (target: ThemeMode) => {
    mode.value = target
    localStorage.setItem(THEME_KEY, target)
    applyTheme(target)
  }

  return { mode, initTheme, toggleTheme, setTheme }
})
