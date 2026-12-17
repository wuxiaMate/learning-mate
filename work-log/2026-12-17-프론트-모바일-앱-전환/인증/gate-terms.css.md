# 로그인과 가입, 정책 읽기

[원본 frontend/src/assets/styles/gate-terms.css](../../../frontend/src/assets/styles/gate-terms.css) · [작업 기록](../README.md)

## 역할과 변경 내용

정문 풍경 아래로 가입 양식을 배치하고 정책과 약관을 작은 화면에서도 스크롤할 수 있게 한다.

## 핵심 코드

```css
/* 수정 · 로그인과 가입, 정책 읽기 */
.app-frame .gate-login {
  grid-template-columns:minmax(0,1fr);
  min-height:100dvh;
  align-items:end;
  padding:calc(14dvh + var(--safe-top)) 0 0;
  --ink:#30251d;
  --muted:#624f40;
  --paper:#fff5e7;
  --line:#cbb594;
}
.gate-login .scene img{object-position:45% center}
.gate-login .scene::after{background:linear-gradient(transparent,#20282266)}
.gate-login .login {
  grid-column:1;
  padding:24px 6cqw calc(20px + var(--safe-bottom));
  border-top:2px solid #e0be83;
  border-radius:22px 22px 0 0;
  box-shadow:0 -4px 28px #281e1e55;
  background:linear-gradient(#fff7ebd9,#fff2e1c2),url('../yard/scroll-fabric.png') center/cover;
}
.gate-login h1{margin:16px 0 8px;font-size:clamp(28px,8cqw,36px);letter-spacing:-.04em}
.gate-login .gate-policies,.policy-page .policy-links{flex-wrap:wrap;gap:8px 16px}
.gate-login .signup input{font-size:16px}
.gate-login .providers button{min-height:50px}
.gate-login .sect-options{min-width:0}
.gate-login .terms-dialog{min-width:0;max-height:calc(100dvh - 40px - var(--safe-top) - var(--safe-bottom))}
.gate-login .terms-dialog-body{padding:4px 16px 16px}
```
