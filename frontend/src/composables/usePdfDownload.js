import { ref } from 'vue'
import { errorMessage } from '@/api/errors'
import { saveStudyPdf } from '@/api/studyAgent'

/** 학습 PDF 내려받기. 한 번에 하나만 받고, 받는 동안 그 자료의 주소를 saving에 둔다. */
export function usePdfDownload() {
  const saving = ref('')
  const notice = ref('')

  async function download(url, params, fileName) {
    if (saving.value) return
    saving.value = url
    notice.value = ''
    try {
      await saveStudyPdf(url, params, fileName)
    } catch (cause) {
      notice.value = errorMessage(cause, 'PDF를 받지 못했어요. 잠시 후 다시 시도해 주세요.')
    } finally {
      saving.value = ''
    }
  }

  return { saving, notice, download }
}
