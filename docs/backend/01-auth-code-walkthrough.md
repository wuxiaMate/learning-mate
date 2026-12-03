# 소셜 로그인 코드 따라 읽기

학습메이트에서 구글 로그인 한 번을 따라가요. 브라우저 주소와 요청 본문을 먼저 보고, 각 메서드에서 **받는 값 → 실행하는 줄 → 다음 메서드로 넘기는 값**을 확인하면 돼요. 예시의 `demo_code`, `demo_state`, 사용자 ID `42`는 설명용 값이에요. 코드 표의 줄 번호는 연결된 파일 기준이에요. API 전체 목록은 기존 명세에서 볼 수 있어요. [소셜 로그인 API 명세](01-auth.md)

| 단계 | 브라우저에서 보이는 일 | 서버에 생기는 일 |
| --- | --- | --- |
| 1. 로그인 화면 열기 | `/login`에서 소셜 로그인 버튼이 보여요. | 이 화면을 여는 흐름에는 인증 API 호출이 없어요. |
| 2. 로그인 버튼 누르기 | 제공자 화면에 갔다가 `/auth/callback/google`로 돌아와요. | `state`를 검증하고 소셜 계정을 찾아요. 기존 회원이면 `LOGIN_USER_ID`가 생겨요. |
| 3. 신규 회원 무호 저장하기 | 같은 콜백 화면에서 무호를 입력하고 가입해요. | 사용자와 소셜 계정을 저장하고 `LOGIN_USER_ID`를 설정해요. |

```mermaid
sequenceDiagram
    participant Vue as 브라우저와 Vue
    participant API as 우리 백엔드
    participant OAuth as 소셜 로그인 제공자
    Vue->>API: GET 인가 URL
    API-->>Vue: URL 반환 및 세션에 state 저장
    Vue->>OAuth: 인가 URL로 이동하여 로그인
    OAuth-->>Vue: Vue 콜백 주소로 돌아옴
    Vue->>API: POST code와 state
    API->>OAuth: 인가 코드 교환 및 프로필 조회
    alt 기존 회원
        API-->>Vue: LOGGED_IN
    else 신규 회원
        API-->>Vue: SIGNUP_REQUIRED
        Vue->>API: POST 무호
        API-->>Vue: 201 Created
    end
    Vue->>API: GET /me
```

## 1. 로그인 화면 열기

### Vue가 `/login` 화면을 선택하는 과정

[main.js 9~14줄](../../frontend/src/main.js#L9)

```js
const app = createApp(App)

app.use(createPinia())
app.use(router)

app.mount('#app')
```

[router/index.js 7~12줄](../../frontend/src/router/index.js#L7)

```js
// 화산 정문 (소셜 로그인)
{
  path: '/login',
  name: 'login',
  component: () => import('@/views/LoginView.vue'),
},
```


| 줄 | 실행되는 일 |
| --- | --- |
| `main.js` 9, 11 | `createApp(App)`으로 Vue 앱을 만들고 Pinia를 연결해요. Pinia는 이후 로그인 사용자 정보를 보관해요. |
| `main.js` 12, 14 | Vue Router를 연결하고 앱을 `#app`에 붙여요. `App.vue`의 `<RouterView />` 자리에 현재 주소와 맞는 화면이 들어가요. |
| `router/index.js` 9~11 | 주소가 `/login`이면 `login`이라는 이름의 라우트를 고르고 `LoginView.vue`를 불러와요. 루트 주소 `/`는 20~25줄의 연무장(`yard`)이고, 로그인하지 않았으면 가드가 이 화면으로 돌려보내요. |
| `router/index.js` 31~32 | 화면 전환 전에 가드가 실행돼요. `/login`에는 `requiresAuth`가 없어서 즉시 반환해요. 이때는 `/api/auth/me`를 조회하지 않아요. |

코드 위치는 앱의 화면 자리, 연무장 라우트, 라우터 가드 순서로 보면 돼요. [App.vue 2줄](../../frontend/src/App.vue#L2) · [router/index.js 20줄](../../frontend/src/router/index.js#L20) · [router/index.js 31줄](../../frontend/src/router/index.js#L31)

### `LoginView.vue`가 로그인 버튼을 만드는 과정

| 줄 | 실행되는 일 |
| --- | --- |
| 9~13 | `PROVIDERS` 배열에서 버튼 이름과 `id`를 가져와요. 백엔드가 지원하는 ID인 `google`, `kakao`, `naver` 버튼을 만들어요. 다른 값을 보내면 백엔드가 `UNSUPPORTED_PROVIDER`를 돌려줘요. |
| 15~31 | URL에 `reason`이 있으면 취소, 로그인 필요, 로그아웃 같은 안내를 준비해요. 오류는 빨간 경고(`role="alert"`)로, 로그아웃은 일반 안내로 보여요. |
| 48~59 | 화면이 열리면 `pageshow` 리스너를 등록하고, `localStorage`에 남은 최근 제공자 버튼에 초점을 둬요. 제공자 화면에서 뒤로 가기를 눌러 캐시된 화면으로 돌아오면 이전 로딩 표시를 풀어요. |
| 87~94 | `v-for`로 버튼을 만들고 `@click="login(provider.id)"`로 클릭 시에만 함수를 호출해요. 버튼이 렌더링된 시점부터 클릭하기 전까지 백엔드 컨트롤러로 넘어가는 단계는 없어요. |

코드 위치는 제공자 배열, 화면 초기화, 클릭 연결이에요. [LoginView.vue 9줄](../../frontend/src/views/LoginView.vue#L9) · [LoginView.vue 48줄](../../frontend/src/views/LoginView.vue#L48) · [LoginView.vue 87줄](../../frontend/src/views/LoginView.vue#L87)

## 2. 로그인 버튼을 눌러 로그인 결과를 받기까지

### 2.1 Vue에서 인가 URL을 요청해요

[LoginView.vue 62~80줄](../../frontend/src/views/LoginView.vue#L62)

```js
async function login(provider) {
  if (loadingProvider.value) return
  error.value = ''
  notice.value = ''
  loadingProvider.value = provider
  try {
    // 백엔드에서 인가 URL을 받고, 브라우저를 제공자의 로그인 화면으로 이동시켜요.
    const url = await getAuthorizeUrl(provider)
    try {
      localStorage.setItem(RECENT_KEY, provider)
    } catch {
      // 저장소가 막혀 있어도 로그인은 이어가요.
    }
    redirectTo(url)
  } catch (e) {
    error.value = errorMessage(e)
    loadingProvider.value = null
  }
}
```

[api/auth.js 7~10줄](../../frontend/src/api/auth.js#L7)

```js
export async function getAuthorizeUrl(provider) {
  const res = await client.get(`/auth/oauth/${provider}/authorize-url`)
  return res.data.data.url
}
```


| 줄 | 실행되는 일 |
| --- | --- |
| `LoginView.vue` 62~66 | 구글 버튼의 `provider.id`가 `"google"`로 들어와요. 이미 요청 중이면 반환하고, 아니면 이전 안내를 지우고 모든 버튼을 잠근 채 구글 버튼을 "이동하는 중…"으로 바꿔요. |
| `LoginView.vue` 69와 `api/auth.js` 7~8 | `await getAuthorizeUrl("google")`이 끝날 때까지 기다려요. Axios 설정의 `baseURL: '/api'`가 붙어서 `GET /api/auth/oauth/google/authorize-url`이 나가요. 개발 환경에서는 Vite가 이 요청을 Spring 서버로 전달해요. |
| `api/auth.js` 9 | 첫 번째 `data`는 Axios의 응답 본문, 두 번째 `data`는 우리 API 응답의 결과 필드예요. 그 안의 `url` 문자열을 뽑아 버튼 함수로 돌려줘요. |
| `LoginView.vue` 70~75 | URL을 받아오면 제공자 ID를 다음 방문 때 초점을 둘 용도로 저장하고, `redirectTo(url)`(`lib/navigation.js`의 `window.location.assign`)로 브라우저를 제공자 화면으로 이동시켜요. |
| `LoginView.vue` 76~79 | URL 요청이 실패하면 에러 문구를 보여주고 버튼의 로딩 상태를 풀어요. |

요청의 공통 설정과 개발 프록시 위치예요. [client.js 5줄](../../frontend/src/api/client.js#L5) · [vite.config.js 15줄](../../frontend/vite.config.js#L15)

### 2.2 `AuthController.getAuthorizeUrl()`이 URL 생성을 맡겨요

[AuthController.java 39~52줄](../../backend/src/main/java/com/wuxiamate/auth/controller/AuthController.java#L39)

```java
@GetMapping("/oauth/{provider}/authorize-url")
public ResponseEntity<ApiResponse<AuthorizeUrlResponse>> getAuthorizeUrl(@PathVariable("provider") String provider,
        HttpServletRequest request) {
    // 요청 경로의 provider 값을 지원하는 OAuthProvider로 변환한다.
    OAuthProvider selected = OAuthProvider.fromPath(provider);

    // 콜백에서 state를 검증할 수 있도록 기존 세션을 사용하고, 없으면 새로 만든다.
    String url = authService.authorizeUrl(selected, request.getSession());

    return ResponseEntity
            .ok()
            .cacheControl(CacheControl.noStore())
            .body(ApiResponse.ok(new AuthorizeUrlResponse(url)));
}
```


| 줄 | 실행되는 일 |
| --- | --- |
| 31과 39 | 클래스의 `@RequestMapping("/api/auth")`와 메서드의 `@GetMapping`을 합쳐 위의 GET 요청을 매핑해요. |
| 40~41 | `@PathVariable`로 `{provider}` 자리에 들어온 `"google"`을 받고, Spring이 현재 요청 객체를 `HttpServletRequest request`에 넣어줘요. |
| 43 | `OAuthProvider.fromPath("google")`을 호출해 `GOOGLE` enum 값을 얻어요. 이 값으로 이후 코드에서 구글의 주소와 설정을 고를 수 있어요. |
| 46 | `request.getSession()`으로 기존 세션을 가져오거나 새 세션을 만들어요. `GOOGLE`과 `HttpSession`을 `AuthService.authorizeUrl()`로 넘겨요. |
| 48~51 | 서비스가 돌려준 URL을 `AuthorizeUrlResponse`에 담고 `ApiResponse.ok()`로 감싼 뒤 HTTP `200 OK`를 반환해요. `noStore()`는 응답에 `Cache-Control: no-store`를 설정해요. |

`OAuthProvider.fromPath()` 31~36줄의 `switch`는 `google`, `kakao`, `naver`를 각각 `GOOGLE`, `KAKAO`, `NAVER`로 바꿔요. 다른 값이면 `UNSUPPORTED_PROVIDER`가 발생해요. enum은 `path`와 인가·토큰·프로필 주소, `scope`를 함께 갖고 있어요. `ApiResponse.ok()`는 결과를 `success: true`, `data: 결과`, `error: null` 형태로 만들어요. [OAuthProvider.java 7줄](../../backend/src/main/java/com/wuxiamate/auth/oauth/OAuthProvider.java#L7) · [OAuthProvider.java 30줄](../../backend/src/main/java/com/wuxiamate/auth/oauth/OAuthProvider.java#L30) · [ApiResponse.java 3줄](../../backend/src/main/java/com/wuxiamate/global/response/ApiResponse.java#L3)

### 2.3 `AuthService.authorizeUrl()`이 로그인 시도를 기억해요

[AuthService.java 39~51줄](../../backend/src/main/java/com/wuxiamate/auth/service/AuthService.java#L39)

```java
public String authorizeUrl(OAuthProvider provider, HttpSession session) {
    // 로그인 시도마다 새 무작위 UUID를 만들고 문자열로 바꾼다.
    String state = UUID.randomUUID().toString();
    String url = oauthClient.authorizeUrl(provider, state);

    // 같은 세션에서 콜백의 state 검증과 로그인 시도 갱신이 겹치지 않도록 잠근다.
    synchronized (WebUtils.getSessionMutex(session)) {
        // 새 로그인 시도를 시작하므로 이전 가입 대기 정보를 지운다.
        session.removeAttribute(PENDING_SIGNUP);
        session.setAttribute(OAUTH_STATE, new OAuthState(provider, state));
    }
    return url;
}
```


| 줄 | 실행되는 일 |
| --- | --- |
| 41 | `UUID.randomUUID()`가 무작위 UUID 객체를 만들고 `toString()`이 문자열로 바꿔요. 이 값은 로그인 요청과 돌아온 콜백을 연결하는 `state`예요. |
| 42 | `oauthClient.authorizeUrl(provider, state)`를 호출해 이 `state`가 포함된 인가 URL을 만들어요. URL이 정상적으로 만들어지면 다음 세션 작업으로 넘어가요. |
| 45 | `WebUtils.getSessionMutex(session)`은 Spring 웹 유틸리티가 제공하는 잠금 대상 조회예요. 전용 잠금 객체가 있으면 그 객체를, 없으면 세션 객체를 써요. `synchronized` 안은 동일한 잠금 객체를 사용하는 요청끼리 한 번에 하나씩 실행돼요. |
| 47~48 | 이전 로그인 시도에서 남은 `PENDING_SIGNUP`을 지우고, 지금의 `(provider, state)`를 `OAuthState`로 묶어 `OAUTH_STATE` 키에 저장해요. 같은 세션에 새 시도를 저장하면 앞서 저장한 `state`가 덮어써져요. |
| 50 | URL 문자열을 컨트롤러로 돌려줘요. 컨트롤러가 응답하면 Vue의 `await getAuthorizeUrl(...)`이 끝나요. |

### 2.4 `OAuthClient.authorizeUrl()`이 주소를 조립해요

실제 실행 순서에서 이 메서드는 **서비스가 `OAUTH_STATE`를 저장하기 직전**에 호출돼요.

[OAuthClient.java 44~67줄](../../backend/src/main/java/com/wuxiamate/auth/oauth/OAuthClient.java#L44)

```java
public String authorizeUrl(OAuthProvider provider, String state) {
    // 제공자의 기본 인가 주소에 OAuth 요청에 필요한 쿼리 파라미터를 추가한다.
    var builder = UriComponentsBuilder
            .fromUriString(provider.authorizeUrl)
            .queryParam("client_id", "{clientId}")
            .queryParam("redirect_uri", "{redirectUri}")
            .queryParam("response_type", "code")
            .queryParam("state", "{state}");

    // scope가 설정된 제공자에게만 요청할 권한 목록을 전달한다.
    if (!provider.scope.isEmpty()) {
        builder.queryParam("scope", "{scope}");
    }

    // 중괄호로 표시한 자리에 실제 값을 채워 넣고, URL에 맞게 인코딩한다.
    return builder
            .encode()
            .buildAndExpand(Map.of(
                "clientId", clientId(provider),
                "redirectUri", redirectUri(provider),
                "state", state,
                "scope", provider.scope)
            ).toUriString();
}
```


| 줄 | 실행되는 일 |
| --- | --- |
| 46~47 | `fromUriString(provider.authorizeUrl)`이 제공자의 기본 인가 주소를 읽어 `UriComponentsBuilder`를 만들어요. `var`는 컴파일러가 오른쪽 반환 타입으로 지역 변수 타입을 추론하게 해요. 여기서는 `UriComponentsBuilder`예요. |
| 48 | `client_id`에 우리 앱의 공개 식별자가 들어갈 자리를 추가해요. |
| 49 | `redirect_uri`에 제공자가 인증을 마친 뒤 브라우저를 돌려보낼 우리 Vue 주소가 들어갈 자리를 추가해요. |
| 50 | `response_type=code`로 제공자에게 인가 코드를 돌려달라고 요청해요. |
| 51 | `state` 자리도 추가해요. `queryParam()`은 같은 빌더를 돌려줘서 다음 호출을 이어 붙일 수 있어요. |
| 54~55 | `scope`가 비어 있지 않으면 요청 권한을 추가해요. 현재 구글에는 `openid email profile`이 설정돼 있어요. |
| 60~65 | `encode()`는 URL과 치환할 값을 인코딩하도록 설정해요. `buildAndExpand(Map.of(...))`가 `{clientId}`, `{redirectUri}`, `{state}`, `{scope}`에 실제 값을 넣고 `UriComponents`를 만들어요. 예를 들어 권한 목록의 공백은 `%20`으로 인코딩돼요. |
| 66 | `toUriString()`이 완성된 주소를 `String`으로 반환해요. 외부 HTTP 요청은 이후 브라우저가 그 주소로 이동할 때 나가요. |

`clientId(provider)`는 예를 들어 `oauth.google.client-id`를 Spring 설정에서 읽어요. 두 번째 인자 `""`는 설정을 못 찾았을 때의 기본값이고, 값이 비어 있으면 `OAUTH_NOT_CONFIGURED`를 던져요. `redirectUri(provider)`는 설정의 기본 주소에 `/google`을 붙여요. 기본 개발 설정이면 `http://localhost:5173/auth/callback/google`이에요. [OAuthClient.java 173줄](../../backend/src/main/java/com/wuxiamate/auth/oauth/OAuthClient.java#L173) · [OAuthClient.java 183줄](../../backend/src/main/java/com/wuxiamate/auth/oauth/OAuthClient.java#L183) · [application.yml 38줄](../../backend/src/main/resources/application.yml#L38)

### 2.5 제공자 인증이 끝나면 Vue 콜백 화면이 열려요

제공자가 브라우저를 인가 URL에 들어 있던 `redirect_uri`로 돌려보내요. 예를 들어 성공 시 주소는 아래처럼 보이고, `OAuthCallbackView.vue`가 열려요. [router/index.js 13줄](../../frontend/src/router/index.js#L13)

```text
/auth/callback/google?code=demo_code&state=demo_state
```

`/auth/callback/google`은 화면 주소예요. Vue가 해당 화면에서 `POST /api/auth/oauth/google/callback`을 호출하는 순간 백엔드 컨트롤러가 실행돼요.

[OAuthCallbackView.vue 19~57줄](../../frontend/src/views/OAuthCallbackView.vue#L19)

```js
onMounted(async () => {
  const { provider } = route.params
  const { code, state, error: providerError } = route.query

  // 제공자가 취소나 오류를 반환하면 사유를 담아 로그인 화면으로 돌아가요.
  if (providerError) {
    const reason = providerError === 'access_denied' ? 'oauth-cancelled' : 'oauth-failed'
    await router.replace({ name: 'login', query: { reason } })
    return
  }

  // code와 state가 각각 단일 문자열이고 값이 들어 있어야 콜백 API를 호출해요.
  if (typeof code !== 'string' || !code || typeof state !== 'string' || !state) {
    phase.value = 'failed'
    error.value = '로그인을 처음부터 다시 시도해 주세요.'
    return
  }

  try {
    // 변수에 담아 둔 code와 state를 백엔드에 넘기기 전에 주소창과 현재 방문 기록에서 쿼리를 지워요.
    await router.replace({ name: 'auth-callback', params: { provider } })
    const result = await completeOAuth(provider, code, state)

    // 미가입이면 추천 무호를 채우고 이 화면에서 가입 폼을 열어요.
    if (result.status === 'SIGNUP_REQUIRED') {
      nickname.value = result.suggestedNickname ?? ''
      phase.value = 'signup'
      await nextTick()
      nicknameInput.value?.focus()
      return
    }

    // 로그인 완료 응답을 받으면 연무장으로 들어가요.
    await router.replace({ name: 'yard' })
  } catch (e) {
    phase.value = 'failed'
    error.value = errorMessage(e)
  }
})
```

[api/auth.js 13~16줄](../../frontend/src/api/auth.js#L13)

```js
export async function completeOAuth(provider, code, state) {
  const res = await client.post(`/auth/oauth/${provider}/callback`, { code, state })
  return res.data.data
}
```


| 줄 | 실행되는 일 |
| --- | --- |
| `OAuthCallbackView.vue` 19~21 | 화면이 붙으면 `onMounted()`가 실행돼요. `route.params`에서 경로 값 `google`을, `route.query`에서 `code`와 `state`를 꺼내요. `error: providerError`는 쿼리의 `error`를 `providerError`라는 지역 이름으로 받는 문법이에요. |
| 24~27 | 제공자 오류가 있으면 로그인 화면으로 돌아가요. `access_denied`면 취소 메시지를 보여주는 `reason`을 전달하고, 다른 오류면 실패 사유를 넘겨요. 이 분기에서 함수가 끝나요. |
| 31~34 | `code`나 `state`가 비어 있거나 단일 문자열이 아니면 실패 화면으로 바꾸고 반환해요. |
| 39 | 이미 꺼내 둔 두 값은 변수에 남은 상태에서 `router.replace()`로 현재 주소와 방문 기록에 있는 쿼리를 지워요. `provider`는 경로에 남겨요. |
| 40과 `api/auth.js` 13~15 | `completeOAuth()`가 JSON `{"code":"demo_code","state":"demo_state"}`을 백엔드에 보내고 공통 응답에서 결과를 돌려줘요. 브라우저의 서비스 세션 쿠키가 같은 앱에 보내지면 백엔드가 인가 URL을 만들 때 사용했던 세션을 찾을 수 있어요. |
| 43~48 | 응답이 `SIGNUP_REQUIRED`면 `suggestedNickname`으로 무호 입력값을 채우고 `phase = 'signup'`으로 바꿔 가입 폼을 열고, 무호 입력 칸에 초점을 둬요. 제안 값이 `null`이나 `undefined`면 빈 문자열을 써요. |
| 52~55 | 가입 필요 분기에 해당하지 않는 정상 응답은 연무장(`yard`)으로 이어져요. 예외가 발생하면 `phase = 'failed'`로 바꾸고 API의 오류 문구를 표시해요. |

### 2.6 `AuthController.callback()`이 JSON을 받고 서비스로 넘겨요

[AuthController.java 58~79줄](../../backend/src/main/java/com/wuxiamate/auth/controller/AuthController.java#L58)

```java
@PostMapping(path = "/oauth/{provider}/callback", consumes = MediaType.APPLICATION_JSON_VALUE)
public ResponseEntity<ApiResponse<OAuthCallbackResponse>> callback(
        @PathVariable String provider,
        @Valid @RequestBody OAuthCallbackRequest body,
        HttpServletRequest request) {

    // 경로에서 받은 제공자 문자열을 enum으로 바꾸고, DTO에서 꺼낸 code와 state를 전달한다.
    // 서비스에서 기존 세션을 조회하고 로그인 성공 시 세션 ID를 바꿀 수 있도록 request를 넘긴다.
    var response = authService.callback(
            OAuthProvider.fromPath(provider),
            body.code(),
            body.state(),
            request
        );

    // 로그인 완료와 가입 필요는 모두 200 OK로 응답하고, 결과를 공통 응답의 data에 담는다.
    // Cache-Control: no-store를 설정해 인증 응답이 캐시에 저장되지 않도록 한다.
    return ResponseEntity
            .ok()
            .cacheControl(CacheControl.noStore())
            .body(ApiResponse.ok(response));
}
```

[OAuthCallbackRequest.java 6~8줄](../../backend/src/main/java/com/wuxiamate/auth/dto/request/OAuthCallbackRequest.java#L6)

```java
public record OAuthCallbackRequest(@NotBlank String code, String state) {

}
```


| 줄 | 실행되는 일 |
| --- | --- |
| 컨트롤러 58 | `POST` 경로의 `consumes`를 `MediaType.APPLICATION_JSON_VALUE`로 제한해요. 이 상수의 값은 `application/json`이고 Spring은 요청의 `Content-Type`을 확인해요. |
| 60~62 | `@PathVariable`이 `google`을 꺼내요. `@RequestBody`가 JSON을 `OAuthCallbackRequest`로 만들고 `@Valid`가 DTO에 붙은 규칙을 실행해요. 현재 `code`의 `@NotBlank` 때문에 누락, 빈 문자열, 공백만 있는 값은 `400 VALIDATION_FAILED`가 돼요. `state`는 서비스에서 세션 값과 비교해요. |
| 66~71 | 문자열 제공자를 다시 enum으로 바꾸고 DTO의 `code()`, `state()`로 값을 읽어요. `request`는 요청 객체 자체를 넘겨요. 서비스 안에서 `getSession(false)`와 `changeSessionId()`를 호출해요. |
| 75~78 | 서비스의 결과를 공통 응답 안에 담고 `200 OK`와 `Cache-Control: no-store`를 설정해요. 가입 필요도 여기서는 정상적으로 판정된 결과예요. |

검증 실패와 비즈니스 오류는 전역 예외 처리기가 코드와 메시지를 공통 응답에 담아 반환해요. Vue의 `errorMessage()`가 그 메시지를 읽어요. [GlobalExceptionHandler.java 13줄](../../backend/src/main/java/com/wuxiamate/global/exception/GlobalExceptionHandler.java#L13) · [api/auth.js 36줄](../../frontend/src/api/auth.js#L36)

### 2.7 `AuthService.callback()`이 같은 로그인 시도인지 확인해요

[AuthService.java 53~74줄](../../backend/src/main/java/com/wuxiamate/auth/service/AuthService.java#L53)

```java
public OAuthCallbackResponse callback(OAuthProvider provider, String code, String state,
        HttpServletRequest request) {
    // 로그인 시작 때 만든 세션이 있을 때만 가져와서 제공자와 state를 확인한다.
    HttpSession session = request.getSession(false);
    consumeState(session, provider, state);

    // state 검증이 끝나면 인가 코드로 제공자의 프로필을 가져온다.
    OAuthProfile profile = oauthClient.fetchProfile(provider, code, state);
    Optional<UserResponse> existing = accounts.loginIfRegistered(provider, profile);

    if (existing.isPresent()) {
        // 기존 회원의 로그인 세션을 설정하고 LOGGED_IN 응답을 만든다.
        UserResponse user = existing.get();
        logIn(request, session, user.id());
        return OAuthCallbackResponse.loggedIn(user);
    }

    // 가입 요청에서 사용할 소셜 계정 정보를 세션에 보관하고, 추천 무호와 함께 SIGNUP_REQUIRED를 반환한다.
    session.setAttribute(PENDING_SIGNUP,
            new PendingSignup(provider, profile.providerUserId(), profile.email()));
    return OAuthCallbackResponse.signupRequired(profile.nickname());
}
```

[AuthService.java 113~127줄](../../backend/src/main/java/com/wuxiamate/auth/service/AuthService.java#L113)

```java
private void consumeState(HttpSession session, OAuthProvider provider, String state) {
    if (session == null) {
        throw new BusinessException(ErrorCode.INVALID_OAUTH_STATE);
    }

    // 중복 콜백이 같은 state를 두 번 사용하지 못하도록 검증과 삭제를 하나의 잠금 안에서 처리한다.
    synchronized (WebUtils.getSessionMutex(session)) {
        // 세션에 OAuthState가 있고 제공자와 state가 모두 일치해야 콜백을 받아들인다.
        if (!(session.getAttribute(OAUTH_STATE) instanceof OAuthState saved) || saved.provider() != provider
                || !saved.state().equals(state)) {
            throw new BusinessException(ErrorCode.INVALID_OAUTH_STATE);
        }
        session.removeAttribute(OAUTH_STATE);
    }
}
```


| 줄 | 실행되는 일 |
| --- | --- |
| 56 | `request.getSession(false)`는 기존 세션만 조회해요. 없으면 `null`이에요. |
| 57과 114~116 | `consumeState()`로 넘어가요. 세션 자체가 없으면 `INVALID_OAUTH_STATE`로 중단해요. |
| 119~123 | 인가 URL을 만들 때 사용한 것과 같은 방식으로 세션 잠금을 얻고 `OAUTH_STATE`를 읽어요. 값이 `OAuthState` 타입일 때만 `saved`로 받아서, `provider`와 `state`가 모두 같은지 확인해요. 하나라도 어긋나면 같은 오류를 던져요. |
| 125 | 검증된 `OAUTH_STATE`를 잠금 안에서 지워요. 동일 잠금을 쓰는 중복 콜백은 이 검증값을 두 번 소비할 수 없어요. 이 검증은 시작한 브라우저 세션과 돌아온 콜백을 연결하는 CSRF 방어예요. |
| 60 | `consumeState()`가 정상 종료된 뒤에야 `fetchProfile()`을 호출해 제공자의 토큰과 프로필을 받아요. |
| 61~73 | 프로필이 돌아오면 연결된 회원을 찾아 기존 회원과 신규 회원으로 나눠요. 이 분기는 2.10에서 이어서 봐요. |

### 2.8 `OAuthClient.exchangeCode()`가 인가 코드를 액세스 토큰으로 바꿔요

`fetchProfile()`의 첫 줄에서 `exchangeCode(provider, code, state)`를 호출해요. `code`는 구글이 브라우저에 돌려준 일회용 교환 값이고, 이 함수가 반환하는 `access_token`은 백엔드가 프로필을 요청할 때 사용할 값이에요.

[OAuthClient.java 114~170줄](../../backend/src/main/java/com/wuxiamate/auth/oauth/OAuthClient.java#L114)

```java
private String exchangeCode(OAuthProvider provider, String code, String state) {
    // Spring Environment에서 제공자별 비밀값을 읽는다. 예를 들어 구글은 oauth.google.client-secret을 사용한다.
    // 설정을 찾지 못하면 기본값인 빈 문자열을 받아 OAUTH_NOT_CONFIGURED 오류로 처리한다.
    String secret = environment.getProperty("oauth." + provider.path + ".client-secret", "");
    if (secret.isBlank()) {
        throw new BusinessException(ErrorCode.OAUTH_NOT_CONFIGURED);
    }

    // 토큰 요청에 앱 정보, 인가 코드, 인가 요청과 같은 redirect URI를 담는다.
    var form = new LinkedMultiValueMap<String, String>();
    form.add("grant_type", "authorization_code");
    form.add("client_id", clientId(provider));
    form.add("client_secret", secret);
    form.add("code", code);
    form.add("redirect_uri", redirectUri(provider));
    // 네이버 토큰 요청에는 콜백으로 받은 state도 함께 보낸다.
    if (provider == OAuthProvider.NAVER) {
        form.add("state", state);
    }

    JsonNode response;

    try {
        // 제공자의 토큰 API에 application/x-www-form-urlencoded 형식으로 POST한다.
        response = client.post()
                .uri(provider.tokenUrl)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .body(JsonNode.class);
    } catch (RestClientResponseException ex) {
        // 429를 제외한 4xx는 로그인 실패로 처리하고, 나머지 HTTP 오류는 제공자 오류로 처리한다.
        var status = ex.getStatusCode();
        throw new BusinessException(status.is4xxClientError() && status.value() != 429 ? ErrorCode.OAUTH_FAILED
                : ErrorCode.OAUTH_PROVIDER_ERROR);
    } catch (RestClientException ex) {
        throw new BusinessException(ErrorCode.OAUTH_PROVIDER_ERROR);
    }

    if (response == null) {
        throw new BusinessException(ErrorCode.OAUTH_PROVIDER_ERROR);
    }

    // 응답 본문에 OAuth 오류가 있으면 액세스 토큰을 꺼내기 전에 처리한다.
    String error = text(response.path("error"));
    if (error != null) {
        throw new BusinessException("server_error".equals(error) || "temporarily_unavailable".equals(error)
                ? ErrorCode.OAUTH_PROVIDER_ERROR
                : ErrorCode.OAUTH_FAILED);
    }

    String token = text(response.path("access_token"));
    if (token == null || token.isBlank()) {
        throw new BusinessException(ErrorCode.OAUTH_PROVIDER_ERROR);
    }
    return token;
}
```


| 줄 | 실행되는 일 |
| --- | --- |
| 117~119 | `Environment.getProperty(...)`가 구글이면 `oauth.google.client-secret`을 읽어요. 기본값은 `""`이고 공백이거나 비어 있으면 `OAUTH_NOT_CONFIGURED`를 던져요. 구글 설정은 `GOOGLE_CLIENT_SECRET` 환경 변수와 연결돼 있어요. |
| 123~125 | 폼 본문을 만들고 `grant_type=authorization_code`로 교환 방식을 지정해요. `clientId(provider)`로 우리 앱의 공개 식별자도 넣어요. |
| 126~128 | 앱 인증에 사용할 비밀값, 제공자가 돌려준 인가 코드, 앞의 인가 URL과 같은 `redirect_uri`를 폼에 넣어요. |
| 130~131 | 네이버 분기에서만 폼에 `state`를 추가해요. 서비스의 세션 `state` 검증은 모든 지원 제공자가 거쳐요. |
| 138~143 | 제공자의 `tokenUrl`로 `POST` 요청을 준비해요. `contentType(...)`과 `body(form)`이 폼 인코딩 형식과 보낼 본문을 지정해요. `retrieve().body(JsonNode.class)`로 응답 JSON을 읽어요. 앞의 `body(form)`은 보내는 데이터, 마지막 `body(JsonNode.class)`는 받는 데이터예요. |
| 144~150 | 제공자가 HTTP 오류를 보내면 429를 제외한 4xx는 `OAUTH_FAILED`, 429 및 다른 HTTP 오류와 통신 오류는 `OAUTH_PROVIDER_ERROR`로 바꿔요. |
| 153~163 | 응답 객체가 없으면 오류를 던져요. 본문에 문자열 `error`가 있으면 그 코드에 따라 로그인 실패 또는 제공자 오류로 처리해요. |
| 165~169 | 응답에서 `access_token` 문자열을 얻어요. 없거나 공백이면 오류를 던지고, 값이 있으면 `fetchProfile()`로 반환해요. |

클라이언트는 생성자에서 `RestClient`를 만들고 HTTP 연결과 읽기 제한 시간을 잡아요. `text(JsonNode)`는 JSON 노드가 문자열이면 그 값을, 그 외에는 `null`을 반환해요. [OAuthClient.java 29줄](../../backend/src/main/java/com/wuxiamate/auth/oauth/OAuthClient.java#L29) · [OAuthClient.java 188줄](../../backend/src/main/java/com/wuxiamate/auth/oauth/OAuthClient.java#L188) · [application.yml 41줄](../../backend/src/main/resources/application.yml#L41)

### 2.9 `OAuthClient.fetchProfile()`이 제공자의 사용자 정보를 읽어요

[OAuthClient.java 69~112줄](../../backend/src/main/java/com/wuxiamate/auth/oauth/OAuthClient.java#L69)

```java
public OAuthProfile fetchProfile(OAuthProvider provider, String code, String state) {
    // 인가 코드를 액세스 토큰으로 교환하고, Bearer 토큰을 붙여 제공자의 프로필 API를 호출한다.
    String token = exchangeCode(provider, code, state);
    JsonNode profile;

    try {
        // profile 예시. {"sub": "123456", "email": "user@example.com", "name": "홍길동"}
        profile = client
                .get()
                .uri(provider.profileUrl)
                .headers(headers -> headers.setBearerAuth(token))
                .retrieve()
                .body(JsonNode.class);
    } catch (RestClientException ex) {
        throw new BusinessException(ErrorCode.OAUTH_PROVIDER_ERROR);
    }

    if (profile == null) {
        throw new BusinessException(ErrorCode.OAUTH_PROVIDER_ERROR);
    }

    // 제공자마다 다른 JSON 필드를 공통 OAuthProfile 형태로 변환한다.
    OAuthProfile result = switch (provider) {
    case GOOGLE ->
        new OAuthProfile(text(profile.path("sub")),
                text(profile.path("email")),
                text(profile.path("name")));
    case KAKAO ->
        new OAuthProfile(profile.path("id").isIntegralNumber() ? profile.path("id").asString() : null,
            text(profile.path("kakao_account").path("email")),
            text(profile.path("kakao_account").path("profile").path("nickname")));
    case NAVER -> {
        JsonNode account = profile.path("response");
        yield new OAuthProfile(text(account.path("id")), text(account.path("email")),
                text(account.path("nickname")));
    }
    };

    // 제공자 사용자 ID는 우리 서비스의 소셜 계정을 조회하는 데 필요하다.
    if (result.providerUserId() == null || result.providerUserId().isBlank()) {
        throw new BusinessException(ErrorCode.OAUTH_PROVIDER_ERROR);
    }
    return result;
}
```


| 줄 | 실행되는 일 |
| --- | --- |
| 71~72 | 받은 `code`를 교환해 `token`에 액세스 토큰을 넣고, JSON 응답을 받을 `profile` 변수를 선언해요. |
| 76~78 | `client.get()`으로 GET을 준비하고 `provider.profileUrl`을 대상 주소로 지정해요. |
| 79 | 람다 `headers -> ...`로 이 요청의 헤더를 설정해요. `setBearerAuth(token)`이 `Authorization: Bearer <token>`을 붙여요. |
| 80~81 | `retrieve()`로 응답 처리 단계를 준비하고 `body(JsonNode.class)`로 본문을 JSON 트리로 읽어 `profile`에 담아요. `JsonNode.class`는 역직렬화할 대상 타입을 알려줘요. |
| 82~88 | HTTP·통신 오류가 나거나 응답 본문이 없으면 `OAUTH_PROVIDER_ERROR`를 던져요. |
| 91~105 | `switch`가 제공자별 JSON 구조를 공통 `OAuthProfile(providerUserId, email, nickname)`로 바꿔요. 구글은 `sub`, `email`, `name`을 읽어요. 카카오는 숫자 `id`를 문자열로 바꾸고 `kakao_account` 안에서 나머지 값을 읽어요. 네이버는 `response` 객체에서 `id`, `email`, `nickname`을 읽어요. |
| 108~111 | 제공자 사용자 ID가 없거나 비어 있으면 오류를 던져요. 필수 ID가 확인되면 공통 프로필을 `AuthService.callback()`으로 돌려줘요. |

구글 응답의 `{"sub":"123456","email":"user@example.com","name":"홍길동"}`은 `OAuthProfile("123456", "user@example.com", "홍길동")`으로 바뀌어요. `"123456"`은 구글에서의 사용자 식별자예요. 우리 DB의 사용자 ID 예시인 `42`는 소셜 계정 연결을 찾은 뒤에 얻어요.

### 2.10 소셜 계정 조회 결과에 따라 로그인하거나 가입을 준비해요

[AuthAccountService.java 30~38줄](../../backend/src/main/java/com/wuxiamate/auth/service/AuthAccountService.java#L30)

```java
@Transactional
public Optional<UserResponse> loginIfRegistered(OAuthProvider provider, OAuthProfile profile) {
    // 제공자와 제공자 사용자 ID로 연결된 계정을 찾는다.
    // 계정을 찾으면 마지막 로그인 시각을 기록하고 연결된 사용자 정보를 반환한다.
    return accounts.findByProviderAndProviderUserId(provider, profile.providerUserId()).map(account -> {
        account.recordLogin(Instant.now());
        return userService.getUser(account.getUser().getId());
    });
}
```

[AuthService.java 129~135줄](../../backend/src/main/java/com/wuxiamate/auth/service/AuthService.java#L129)

```java
private void logIn(HttpServletRequest request, HttpSession session, Long userId) {
    // 세션 고정 공격을 막기 위해 로그인 성공 시 기존 세션의 ID를 바꾼다.
    request.changeSessionId();
    // 이후 인증이 필요한 요청에서 사용할 사용자 ID를 세션에 저장한다.
    session.setAttribute(SessionConst.LOGIN_USER_ID, userId);
    session.removeAttribute(PENDING_SIGNUP);
}
```


| 코드 위치 | 실행되는 일 |
| --- | --- |
| `AuthService.callback()` 61 | `accounts.loginIfRegistered(provider, profile)`를 호출해 서비스에 이미 연결된 계정이 있는지 확인해요. |
| `AuthAccountService` 30~34 | `@Transactional` 범위에서 `findByProviderAndProviderUserId()`로 `social_accounts`를 조회해요. 예시 키는 `(GOOGLE, "123456")`이에요. `Optional`에 계정이 있을 때만 `map` 내부가 실행돼요. |
| `AuthAccountService` 35~37 | 계정이 있으면 마지막 로그인 시간을 업데이트하고, 연결된 우리 서비스 사용자 ID로 `UserService.getUser()`를 호출해요. 반환은 `Optional<UserResponse>`이고, 연결이 없으면 빈 `Optional`이에요. |
| `AuthService.callback()` 63~67 | 기존 회원이면 `existing.get()`으로 사용자 응답을 꺼내 `logIn(request, session, user.id())`을 실행하고 `LOGGED_IN`을 반환해요. 이 응답에는 사용자 정보가 들어가요. |
| `AuthService.logIn()` 131~134 | `changeSessionId()`로 현재 세션 ID를 바꾸고, 세션에 `LOGIN_USER_ID = 42`를 넣고, 남은 `PENDING_SIGNUP`을 지워요. 이후 보호된 API는 이 사용자 ID로 로그인 여부를 판단해요. |
| `AuthService.callback()` 71~73 | 연결이 없으면 `PendingSignup(provider, providerUserId, email)`을 같은 세션에 저장하고 `SIGNUP_REQUIRED`와 추천 무호를 반환해요. 이 분기는 가입 폼을 열 준비가 된 상태예요. 사용자 생성과 `LOGIN_USER_ID` 저장은 3단계의 가입 요청에서 이어져요. |

계정 조회 키, 사용자 정보 조회, 두 콜백 응답을 만드는 위치예요. [SocialAccountRepository.java 17줄](../../backend/src/main/java/com/wuxiamate/user/repository/SocialAccountRepository.java#L17) · [UserService.java 25줄](../../backend/src/main/java/com/wuxiamate/user/service/UserService.java#L25) · [OAuthCallbackResponse.java 7줄](../../backend/src/main/java/com/wuxiamate/auth/dto/response/OAuthCallbackResponse.java#L7)

## 3. 신규 회원이 무호를 설정하고 저장하는 과정

### 3.1 가입 폼이 입력값을 모아 API로 보내요

가입 폼은 `SIGNUP_REQUIRED`를 받았을 때 같은 `OAuthCallbackView.vue` 안에서 열려요. 이미 가입한 회원은 위의 로그인 완료 분기에서 바로 연무장(`yard`)으로 이동해요.

[OAuthCallbackView.vue 59~81줄](../../frontend/src/views/OAuthCallbackView.vue#L59)

```js
async function submitSignup() {
  if (busy.value) return
  error.value = ''

  // 앞뒤 공백을 없애고 코드 포인트 기준으로 무호 길이를 확인해요. 백엔드도 길이를 검사해요.
  const value = nickname.value.trim()
  const length = Array.from(value).length
  if (length < 2 || length > 12) {
    error.value = '무호를 2~12자로 입력해 주세요.'
    return
  }

  busy.value = true
  try {
    // 무호만 전송해요. 백엔드는 콜백 이후 세션에 보관한 소셜 계정 정보로 가입을 완료해요.
    await signup(value)
    await router.replace({ name: 'yard' })
  } catch (e) {
    error.value = errorMessage(e)
  } finally {
    busy.value = false
  }
}
```


| 줄 | 실행되는 일 |
| --- | --- |
| 88, 90, 95, 101 | `v-else-if`로 `phase === 'signup'`일 때만 폼을 보여줘요. `v-model="nickname"`이 입력값과 Vue 상태를 연결해요. `@submit.prevent`는 브라우저의 기본 폼 제출을 막고 `submitSignup()`을 실행해요. `busy`면 버튼이 비활성화돼요. |
| 60~61 | 이미 가입 요청 중이면 바로 반환하고, 새 요청을 처리할 때는 이전 에러를 지워요. |
| 64~69 | `trim()`으로 앞뒤 공백을 제거하고 `Array.from(value).length`로 유니코드 코드 포인트 개수를 세요. 2~12자 범위 밖이면 메시지를 띄우고 API를 호출하기 전에 반환해요. |
| 71~75 | `busy`를 켜고 `await signup(value)`를 실행해요. 예를 들어 입력이 `"검객"`이면 `POST /api/auth/signup`의 본문은 `{"nickname":"검객"}`이에요. 저장 요청이 성공하면 연무장(`yard`)으로 이동해요. |
| 76~80 | 실패하면 메시지를 보여주고 `finally`에서 성공·실패와 상관없이 `busy`를 풀어요. |

폼 연결과 API 함수의 위치예요. [OAuthCallbackView.vue 90줄](../../frontend/src/views/OAuthCallbackView.vue#L90) · [api/auth.js 19줄](../../frontend/src/api/auth.js#L19)

### 3.2 `AuthController.signup()`이 가입을 요청하고 `201 Created`를 반환해요

[AuthController.java 82~90줄](../../backend/src/main/java/com/wuxiamate/auth/controller/AuthController.java#L82)

```java
@PostMapping(path = "/signup", consumes = MediaType.APPLICATION_JSON_VALUE)
public ResponseEntity<ApiResponse<UserResponse>> signup(
        @RequestBody SignupRequest body,
        HttpServletRequest request) {
    return ResponseEntity
            .status(HttpStatus.CREATED)
            .cacheControl(CacheControl.noStore())
            .body(ApiResponse.ok(authService.signup(body.nickname(), request)));
}
```


| 줄 | 실행되는 일 |
| --- | --- |
| 82 | 클래스 경로와 합쳐 `POST /api/auth/signup`을 받아요. 본문 형식은 JSON이에요. |
| 84~85 | `@RequestBody`가 JSON을 `SignupRequest`로 바꿔요. `request`는 기존 세션을 읽고 로그인 성공 시 세션 ID를 바꾸는 데 전달해요. |
| 86~89 | `body.nickname()`으로 무호를 꺼내 `authService.signup()`에 넘겨요. 서비스가 성공하면 반환한 `UserResponse`를 `ApiResponse.ok()`로 감싸 `201 Created`를 보내요. 응답에는 `no-store`가 붙어요. |

가입 요청 DTO의 입력 규칙은 이 서비스의 길이 검사에서 적용돼요. `WebConfig`는 `/api/auth/signup`을 로그인 인터셉터에서 제외하고, 가입에 필요한 선행 정보는 다음 서비스 메서드에서 확인해요. [SignupRequest.java 4줄](../../backend/src/main/java/com/wuxiamate/auth/dto/request/SignupRequest.java#L4) · [WebConfig.java 28줄](../../backend/src/main/java/com/wuxiamate/global/config/WebConfig.java#L28)

### 3.3 `AuthService.signup()`이 가입 자격과 입력을 확인해요

[AuthService.java 76~111줄](../../backend/src/main/java/com/wuxiamate/auth/service/AuthService.java#L76)

```java
public UserResponse signup(String rawNickname, HttpServletRequest request) {
    // 무호의 앞뒤 공백을 제거하고 유니코드 코드 포인트 기준으로 2~12자인지 확인한다.
    String nickname = rawNickname == null ? "" : rawNickname.strip();
    int length = nickname.codePointCount(0, nickname.length());
    if (length < 2 || length > 12) {
        throw new BusinessException(ErrorCode.VALIDATION_FAILED);
    }

    // 콜백에서 저장한 가입 대기 정보로 제공자와 계정 ID를 확인한다. 세션이나 정보가 없으면 가입을 다시 시작해야 한다.
    HttpSession session = request.getSession(false);
    if (session == null || !(session.getAttribute(PENDING_SIGNUP) instanceof PendingSignup pending)) {
        throw new BusinessException(ErrorCode.SIGNUP_SESSION_EXPIRED);
    }

    UserResponse user;

    try {
        user = accounts.register(pending.provider(), pending.providerUserId(), pending.email(), nickname);
    }
    catch (DataIntegrityViolationException ex) {
        // 원인 예외를 따라가며 소셜 계정 중복 제약 위반인지 확인한다.
        // 해당 위반이면 가입 대기 정보를 지우고 이미 연결된 계정이라는 오류를 반환한다.
        for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
            if (cause instanceof ConstraintViolationException constraint
                    && "uk_social_accounts_provider_user".equals(constraint.getConstraintName())) {
                session.removeAttribute(PENDING_SIGNUP);
                throw new BusinessException(ErrorCode.SOCIAL_ACCOUNT_ALREADY_LINKED);
            }
        }
        throw ex;
    }

    // 가입이 완료되면 기존 회원과 같은 방식으로 로그인 세션을 설정한다.
    logIn(request, session, user.id());
    return user;
}
```


| 줄 | 실행되는 일 |
| --- | --- |
| 78~82 | `rawNickname`이 `null`이면 빈 문자열을 쓰고, 값이 있으면 `strip()`으로 양쪽 공백을 제거해요. `codePointCount()`가 유니코드 코드 포인트 단위로 길이를 확인하고 2~12자 범위 밖이면 `VALIDATION_FAILED`를 던져요. |
| 85~88 | `request.getSession(false)`로 기존 세션만 찾아요. 세션이 없거나 `PENDING_SIGNUP` 값의 타입이 `PendingSignup`이 아니면 `SIGNUP_SESSION_EXPIRED`를 던져요. 정상이라면 패턴 변수 `pending`에서 이전 콜백의 제공자·계정 ID·이메일을 읽을 수 있어요. |
| 90~93 | 반환받을 `UserResponse user`를 선언해요. `accounts.register()`에는 세션에서 읽은 소셜 계정 정보와 이번 요청에서 검증한 무호를 보내요. |
| 95~105 | DB 무결성 오류가 발생하면 원인 예외를 따라가며 `uk_social_accounts_provider_user`인지 확인해요. 같은 제공자 계정이 이미 연결된 경우 가입 대기를 지우고 `SOCIAL_ACCOUNT_ALREADY_LINKED`를 던져요. 다른 무결성 오류는 기존 예외를 다시 던져요. |
| 109~110 | 등록이 정상적으로 반환되면 `logIn()`으로 세션 ID를 바꾸고 `LOGIN_USER_ID`를 저장하고 `PENDING_SIGNUP`을 지워요. 사용자 데이터를 컨트롤러로 반환해요. |

소셜 계정 중복을 판단하는 DB 키는 `(provider, provider_user_id)`예요. [SocialAccount.java 29줄](../../backend/src/main/java/com/wuxiamate/user/entity/SocialAccount.java#L29)

### 3.4 `AuthAccountService.register()`가 사용자와 소셜 계정을 저장해요

[AuthAccountService.java 40~48줄](../../backend/src/main/java/com/wuxiamate/auth/service/AuthAccountService.java#L40)

```java
@Transactional
public UserResponse register(OAuthProvider provider, String providerUserId, String email, String nickname) {
    Instant now = Instant.now();
    // 사용자 생성과 소셜 계정 연결을 한 트랜잭션에서 처리한다.
    User user = users.save(User.signUp(nickname, now));
    // 연결을 저장하고 SQL을 바로 실행해 중복 제약 위반이 있으면 서비스에서 처리할 수 있게 한다.
    accounts.saveAndFlush(SocialAccount.link(user, provider, providerUserId, email, now));
    return UserResponse.of(user, List.of(provider));
}
```


| 줄 | 실행되는 일 |
| --- | --- |
| 40~42 | `@Transactional`로 사용자와 소셜 계정 저장을 한 트랜잭션에서 처리해요. `Instant.now()`로 두 레코드에서 사용할 현재 시각을 구해요. |
| 44 | `User.signUp(nickname, now)`가 무호, 기본 시간대 `Asia/Seoul`, 약관 동의 시각으로 사용자 객체를 만들어요. `users.save()`가 `users`에 해당 사용자를 저장해요. |
| 46 | `SocialAccount.link(...)`가 저장한 사용자와 제공자 계정을 연결하고 `now`를 첫 로그인 시각으로 기록해요. `saveAndFlush()`로 변경을 DB에 즉시 보내므로 중복 제약 오류를 이 가입 흐름에서 처리할 수 있어요. 트랜잭션 성공 여부는 이후 커밋까지 포함해 결정돼요. |
| 47 | `UserResponse.of(user, List.of(provider))`가 우리 사용자 ID, 무호, 시간대, 제공자 목록을 응답으로 만들어요. 이 값이 `AuthService.signup()`으로 돌아가 세션 설정에 사용돼요. |

두 엔티티 생성 메서드와 응답 DTO 위치예요. [User.java 51줄](../../backend/src/main/java/com/wuxiamate/user/entity/User.java#L51) · [SocialAccount.java 74줄](../../backend/src/main/java/com/wuxiamate/user/entity/SocialAccount.java#L74) · [UserResponse.java 8줄](../../backend/src/main/java/com/wuxiamate/user/dto/response/UserResponse.java#L8)

### 3.5 연무장(`yard`)으로 이동하면서 `/me`로 로그인 상태를 확인해요

기존 회원과 가입을 마친 신규 회원 모두 이 과정을 거쳐요. 라우터 가드는 브라우저 화면 진입을 확인하고, 서버는 별도로 API를 보호해요.

[router/index.js 31~41줄](../../frontend/src/router/index.js#L31)

```js
router.beforeEach(async (to) => {
  if (!to.meta.requiresAuth) return

  try {
    await useAuthStore().refresh()
  } catch (error) {
    // 401은 로그인이 필요한 경우로 처리하고, 그 외 오류는 세션 확인 실패로 안내해요.
    const reason = error.response?.status === 401 ? 'login-required' : 'session-check-failed'
    return { name: 'login', query: { reason } }
  }
})
```

[LoginInterceptor.java 18~27줄](../../backend/src/main/java/com/wuxiamate/global/interceptor/LoginInterceptor.java#L18)

```java
public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
    // 컨트롤러 실행 전에 기존 세션에서 로그인 사용자 ID를 확인한다. 세션이나 ID가 없으면 401로 처리한다.
    HttpSession session = request.getSession(false);
    if (session == null || !(session.getAttribute(SessionConst.LOGIN_USER_ID) instanceof Long userId)) {
        throw new BusinessException(ErrorCode.UNAUTHENTICATED);
    }
    // 검증한 ID를 현재 요청에 넣어 @LoginUser 인자를 채울 때 사용하도록 한다.
    request.setAttribute(SessionConst.LOGIN_USER_ID, userId);
    return true;
}
```

[AuthController.java 93~99줄](../../backend/src/main/java/com/wuxiamate/auth/controller/AuthController.java#L93)

```java
@GetMapping("/me")
public ResponseEntity<ApiResponse<UserResponse>> me(@LoginUser Long userId) {
    return ResponseEntity
            .ok()
            .cacheControl(CacheControl.noStore())
            .body(ApiResponse.ok(userService.getUser(userId)));
}
```


| 코드 위치 | 실행되는 일 |
| --- | --- |
| `router/index.js` 20~25, 31~35 | 연무장(`yard`)은 `requiresAuth: true`라서 가드가 `useAuthStore().refresh()`를 기다려요. 연무장은 받아 온 사용자의 무호를 상태판과 설정에 보여 줘요. |
| `stores/auth.js` 8~14와 `api/auth.js` 25~27 | `getMe()`가 `GET /api/auth/me`를 호출해요. 성공하면 `store.user`에 응답을 저장하고, 실패하면 사용자 정보를 비운 뒤 예외를 가드로 넘겨요. |
| `WebConfig` 31~37 | `/me`는 `/api/**` 검사 대상이고 제외 경로에 없으므로 요청이 `LoginInterceptor`를 통과해야 해요. |
| `LoginInterceptor` 20~26 | 기존 세션에서 `LOGIN_USER_ID`가 `Long`인지 확인해요. 없으면 `401 UNAUTHENTICATED`를 던지고, 있으면 인증된 ID를 현재 요청 속성에 넣고 `true`로 진행시켜요. |
| `LoginUserArgumentResolver` 20~23, 32~36 | `@LoginUser Long` 파라미터에만 적용돼요. 인터셉터가 방금 넣은 요청 속성을 읽고 `Long`을 메서드 인자로 돌려줘요. |
| `AuthController.me()` 94~98 | 사용자 ID로 `userService.getUser()`를 호출하고 `200 OK`를 반환해요. `getUser()`는 사용자와 연결된 제공자 목록을 조회해 `UserResponse`를 만들어요. |
| `router/index.js` 36~40 | 인증 확인이 성공하면 화면 진입이 이어져요. 실패하면 상태 코드가 401인지에 따라 `reason`을 정하고 `login` 화면으로 돌려보내요. |

`/me` 호출, Pinia 갱신, 컨트롤러 인자 처리의 위치예요. [api/auth.js 25줄](../../frontend/src/api/auth.js#L25) · [stores/auth.js 8줄](../../frontend/src/stores/auth.js#L8) · [LoginUserArgumentResolver.java 20줄](../../backend/src/main/java/com/wuxiamate/global/resolver/LoginUserArgumentResolver.java#L20) · [UserService.java 25줄](../../backend/src/main/java/com/wuxiamate/user/service/UserService.java#L25)

## 세션에 어떤 값이 남는지 따라가기

아래 표는 로그인 전 새 세션에서 시작한 예시예요. 한 브라우저에서 인가 URL 응답, 콜백 응답, 가입 응답 순서로 값을 추적해 보면 각 단계의 끝을 확인할 수 있어요.

| 시점 | 브라우저가 받은 결과 | 서버 세션 |
| --- | --- | --- |
| 인가 URL 요청 직후 | `200`과 외부 인가 URL | `OAUTH_STATE = (GOOGLE, demo_state)` |
| 콜백에서 기존 회원으로 판정 | `200 LOGGED_IN` | `OAUTH_STATE`를 소비하고 세션 ID를 바꾼 뒤 `LOGIN_USER_ID = 42` 저장 |
| 콜백에서 신규 회원으로 판정 | `200 SIGNUP_REQUIRED` | `OAUTH_STATE`를 소비하고 `PENDING_SIGNUP = (GOOGLE, "123456", 이메일)` 저장 |
| 신규 회원 무호 저장 성공 | `201`과 생성된 사용자 정보 | 세션 ID를 바꾸고 `LOGIN_USER_ID`를 저장한 뒤 `PENDING_SIGNUP` 삭제 |

소스에서 시도마다 달라지는 `state`의 실제 저장 지점, 기존 회원 처리, 신규 회원 가입 완료 지점이에요. [AuthService.java 48줄](../../backend/src/main/java/com/wuxiamate/auth/service/AuthService.java#L48) · [AuthService.java 63줄](../../backend/src/main/java/com/wuxiamate/auth/service/AuthService.java#L63) · [AuthService.java 109줄](../../backend/src/main/java/com/wuxiamate/auth/service/AuthService.java#L109)
