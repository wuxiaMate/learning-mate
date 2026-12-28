import { ref } from 'vue'
import { errorMessage } from '@/api/errors'
import { alarmStatus, disableAlarm, enableAlarm } from '@/lib/push'
import { useAuthStore } from '@/stores/auth'

/** 이 기기의 일정 알림 켜기·끄기와 안내 문구 */
export function useAlarmSetting() {
  const userId = useAuthStore().user?.id
  const status = ref(alarmStatus(userId))
  const saving = ref(false)
  const error = ref('')

  /**
   * 알림 켜기·끄기
   * 1. 처리하는 동안 중복 요청 무시
   * 2. 권한을 허용하지 않았거나 등록에 실패하면 이유 안내
   */
  async function change(on) {
    if (saving.value) return
    saving.value = true
    error.value = ''
    try {
      if (!on) await disableAlarm(userId)
      else if (!(await enableAlarm(userId))) error.value = '알림을 허용하지 않아 켜지 못했어요.'
    } catch (cause) {
      error.value = errorMessage(
        cause,
        on
          ? '알림을 켜지 못했어요. 잠시 후 다시 시도해 주세요.'
          : '알림을 끄지 못했어요. 잠시 후 다시 시도해 주세요.',
      )
    } finally {
      status.value = alarmStatus(userId)
      saving.value = false
    }
  }

  return { userId, status, saving, error, change }
}
