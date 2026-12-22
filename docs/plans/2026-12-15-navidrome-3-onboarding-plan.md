# Navidrome 3: onboarding per provider (#250) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task.

**Goal:** Add a Navidrome (OpenSubsonic) account from the phone, at first run or from Manage media providers.

**Architecture:** The provider kind travels in the onboarding keys (`OnboardingServerKey`, `AddAccountKey`,
`OnboardingLoginKey`) to `SessionRepository.checkServer` / `login` (which take it since #249). Kind-aware texts and
the Quick Connect gate live in `:feature:onboarding`; the kind's name and icon in `:core:ui`.

**Tech Stack:** Kotlin, Compose M3 Expressive, Navigation 3, Hilt, Roborazzi/compose screenshot tests.

**Spec:** issue #250; `docs/plans/2026-12-15-libraries-navidrome-audiomuse-design.md`.

## Global Constraints

- Phone only: TV onboarding stays Jellyfin (`OnboardingServerKey()` with the default kind).
- API keys are #257, not here.
- No new module edge; `:feature:onboarding` and `:feature:settings` share only `:core:ui` helpers.

## Review Focus

- Sign in again on a Subsonic account must log in as Subsonic (the settings entry builds the login key).
- A saved back stack from before this change (`OnboardingServerKey` was an object) must still restore.
- A plain web server at the address: Subsonic says "not an OpenSubsonic server", Jellyfin keeps its text.

---

### Task 1: the kind through keys and view models

**Files:** `core/navigation/.../OnboardingKeys.kt`, `feature/onboarding/.../server/*`, `.../login/*`,
`feature/settings/.../SettingsEntry.kt`, `app-tv/.../TvActivity.kt`, `feature-tv/onboarding/.../TvOnboardingEntry.kt`,
tests `ServerViewModelTest`, `LoginViewModelTest`.

**Interfaces (produces):**
- `data class OnboardingServerKey(val provider: ProviderKind = ProviderKind.Jellyfin)`,
  `data class AddAccountKey(val provider: ProviderKind = ProviderKind.Jellyfin)`,
  `OnboardingLoginKey(baseUrl, serverName, returnSteps = 0, provider = ProviderKind.Jellyfin)`.
- `ServerUiState.provider`; `ServerError.NotJellyfin` renamed `NotThisProvider`.
- `QuickConnectAvailability.Hidden` for a provider without Quick Connect (Subsonic): no request made.

Steps (RED first): ServerViewModel passes the key's kind to `checkServer` and into the login key; a Subsonic
`Failed(Unknown)` is `NotThisProvider`; LoginViewModel passes the kind to `login`, and for Subsonic never asks
`isQuickConnectEnabled` and reports `Hidden`. SettingsEntry's Sign in again passes `account.provider`.

### Task 2: screens

**Files:** `core/ui/.../ProviderKinds.kt` (`ProviderKind.label`, `.icon`), onboarding `ServerScreen`, `LoginScreen`, new
`picker/ProviderPickerScreen.kt` + `ProviderPickerEntry.kt` (`OnboardingProviderKey`), `app/.../OnboardingHost.kt`
(starts at the picker), settings `ProvidersScreen` (picker lists both kinds, account row says the provider), strings,
screenshot tests.

- Server screen: hint and body per kind ("Navidrome or another OpenSubsonic server",
  `http://navidrome.local:4533`); `NotThisProvider` / `Unsupported` texts per kind.
- Login: no Quick Connect button or note when `Hidden`.
- First run: picker of two `OutlinedCard`s like the app mode step -> `OnboardingServerKey(kind)`.
- Screenshots: picker, server screen per kind, login without Quick Connect, accounts with both kinds
  (light/dark, 1.0/2.0 as the module's tests do).

### Task 3: docs

`expressive-design` component map rows (picker, account row), `subsonic` skill note on onboarding, CHANGELOG line.

## Rulings

- 41 / 42 stay `Unauthorized` and show the wrong-password text (Navidrome always accepts token auth; the issue's
  `message` + `helpUrl` would need `MqError.Unauthorized` to carry text). Cost: a rare LDAP Subsonic server reads
  "wrong password".
- The Robolectric UI test is replaced by a ViewModel test of the picker's navigation unless the module already
  runs Robolectric Compose tests.
