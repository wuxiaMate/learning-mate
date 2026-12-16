# TogetherJoinPanel.vue

[원본 파일](../../../frontend/src/components/panels/TogetherJoinPanel.vue)

서버의 비밀번호 여부를 입장 준비 패널의 잠금 표시에 사용한다.

```vue
<script setup>
// ... 기존 선언 생략
const locked = computed(
  () => Boolean(room.value?.passwordProtected ?? room.value?.password) && !room.value.owned && !editing,
) // 수정
</script>
```
