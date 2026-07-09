import { defineStore } from 'pinia'
import { ref } from 'vue'

export const useLabStore = defineStore('lab', () => {
  const currentExperiment = ref<{
    id: string
    title: string
    type: 'zero-code' | 'low-code'
    notebookUrl?: string
    config?: Record<string, any>
  } | null>(null)

  const sessionId = ref<string>('')
  const isRunning = ref(false)

  function setExperiment(exp: typeof currentExperiment.value) {
    currentExperiment.value = exp
  }

  function setSession(id: string) {
    sessionId.value = id
  }

  function reset() {
    currentExperiment.value = null
    sessionId.value = ''
    isRunning.value = false
  }

  return { currentExperiment, sessionId, isRunning, setExperiment, setSession, reset }
})
