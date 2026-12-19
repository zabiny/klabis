---
paths:
  - "backend/src/main/java/com/klabis/authorizationserver/**"
  - "backend/src/main/java/com/klabis/common/security/**"
  - "backend/src/main/java/com/klabis/common/authorization/**"
  - "backend/src/main/java/com/klabis/common/users/**"
  - "backend/src/main/java/com/klabis/**/infrastructure/mvc/**"
---

# Security extension points

Klabis-specific hooks on top of Spring Security / Spring Authorization Server. Filter-chain and JWT theory: Spring docs linked from `backend/docs/README.md`.

## Spring Security 7

- The authorization server uses the `http.oauth2AuthorizationServer(...)` DSL, not `new OAuth2AuthorizationServerConfigurer()`.
- The auth server chain (`securityMatcher(getEndpointsMatcher())`) cannot include `/login` — login needs its own filter chain.

## Extension points

- **`KlabisAuthorizationServerCustomizer`** (`authorizationserver`) — wires Klabis-specific behaviour into the authorization server chain (registered clients, token customizers).
- **JWT custom claims** — user access tokens carry `registrationNumber`, `memberIdUuid` and `user_id`, but no `authorities`: `KlabisJwtAuthenticationToken.getAuthorities()` reads them per request from the `AuthorizationSnapshot`, so permission changes apply without re-login. `client_credentials` tokens keep scope-derived `authorities`. `Authority.isKnownAuthority()` filters out the `FACTOR_PASSWORD` authority that `DaoAuthenticationProvider` auto-adds for the MFA framework.
- **`CurrentUserArgumentResolver` + `MemberIdToUuidConverter`** (`members.infrastructure.mvc`) — resolve `@ActingUser` (`UserId`, `CurrentUserData`) and `@ActingMember` (`MemberId`) controller parameters of every module from the JWT. Usage in controllers: `backend-patterns` (`references/rest-controller.md`).
- **`KlabisUserDetailsService`** (`authorizationserver`) — bridges the `users` aggregate and the `Authority` enum into Spring Security `UserDetails`.
- **Authentication entry points** (`AuthorizationServerConfiguration`) — validate the OAuth2 `redirect_uri` against `RegisteredClientRepository` before redirecting (prevents an open redirector).
