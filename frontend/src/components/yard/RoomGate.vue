<script setup>
/**
 * 배경 속 전각 (합동 수련방 입구)
 * - 지붕·처마·기둥·바닥을 잇는 테두리가 은은하게 빛나고, 가리키거나 누르면 더 밝아짐
 * - 전각 안쪽 어디를 눌러도 입장, 키보드와 화면 낭독기는 현판 버튼 사용
 */
import { ref } from 'vue'

const emit = defineEmits(['enter'])
const sign = ref(null)

// 배경 그림(1080×1920) 좌표. 오른쪽은 그림 밖까지 이어 화면 끝에 세로선이 생기지 않게 한다.
const OUTLINE =
  'M1100 721 L907 725 L880 717 Q886 702 870 699 Q857 708 863 728 L867 742 L857 750 L860 764 ' +
  'Q842 804 800 831 L785 826 L780 838 Q700 873 602 876 L587 861 L577 868 L580 918 L603 930 ' +
  'L606 946 L640 950 Q672 966 676 984 L692 994 L692 1192 L685 1197 L685 1217 L1100 1217'

/**
 * 전각으로 들어가기
 * 1. 창을 닫은 뒤 초점이 돌아올 수 있게 현판에 초점
 * 2. 입장 알림
 */
function enter() {
  sign.value?.focus({ preventScroll: true })
  emit('enter')
}
</script>

<template>
  <div class="room-entrance">
    <svg class="room-gate" viewBox="560 680 520 560" aria-hidden="true">
      <path class="room-gate-area" :d="`${OUTLINE}Z`" @click="enter" />
      <path class="room-gate-line" :d="OUTLINE" />
    </svg>
    <button ref="sign" type="button" class="room-sign" @click="enter">합동 수련방</button>
  </div>
</template>
