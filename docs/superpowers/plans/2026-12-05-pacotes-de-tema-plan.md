# Pacotes de tema Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans (inline, escolha do dono) to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax.

**Goal:** Trocar as 7 escolhas independentes de tema por 10 pacotes prontos numa galeria única.

**Architecture:** `ThemePreset` (enum, 1 pacote = 1 `HomeLayout` + 1 `ScreenStyles.Set`) é a única fonte. Escolher grava, numa só edição do DataStore, `home_layout` e as 6 chaves `style_*`; todos os leitores atuais (`AppRoot`, `screenStyles()`, `AutoOverlay`) ficam como estão. Os Homes H (Trilho) e J (Oito) saem.

**Tech Stack:** Kotlin, Jetpack Compose (sem Material3), DataStore, JUnit.

**Spec:** `docs/superpowers/specs/2026-12-05-pacotes-de-tema-design.md`

## Global Constraints

- minSdk 27, tela 1024×600 (~534 dp úteis), alvos de toque ≥ 48 dp; seguir claro/escuro e "Tamanho da interface".
- Claro/escuro, modo noturno e Tamanho da interface continuam independentes.
- `OverlayStyle.of` continua derivado do Home.
- Sem quebrar quem já tem escolha salva: Home salvo que sobrou vira o pacote dele; H/J (ou ausente) vira o pacote A.
- Nome do Home preservado: letras A B C D E F G I K L (sem renumerar).

## Review Focus

- `homeLayout` salvo como "Trilho"/"Oito" (de versão anterior) → pacote A, sem crash (`HomeLayout.fromName` já cai em Atual; testado).
- Estilos salvos antigos que não combinam com o pacote → normalizados uma única vez (`presets_applied`); depois a escolha manual por debug (`ThemeSetActivity --es style`) não é revertida.
- Galeria com 10 cartões a 1024×534 dp nos 3 tamanhos (Normal/Grande/Extra) sem cortar.

---

### Task 1: `ThemePreset` e saída de H/J

**Files:**
- Create: `app/src/main/java/com/rocha/jancarlauncher/ui/home/ThemePreset.kt`, `app/src/test/java/com/rocha/jancarlauncher/ui/home/ThemePresetTest.kt`
- Modify: `ui/home/HomeLayout.kt` (remover `Trilho`, `Oito`), `ui/home/HomeLayouts.kt` (veil, `HomeArrangement`, `LayoutTrilho`, `LayoutOito`, `READY_LAYOUTS`), `overlay/OverlayStyle.kt`, `HomeLayoutTest.kt`

**Interfaces:**
- Produces: `enum class ThemePreset(val layout: HomeLayout, val styles: ScreenStyles.Set)`; `ThemePreset.of(layout: HomeLayout): ThemePreset`; `ThemePreset.styleMap(): Map<String, String>` (chaves de `SettingsStore.STYLE_KEYS` → nome da opção); `ThemePreset.matches(layout: HomeLayout, styleMap: Map<String,String>): Boolean`.

- [ ] **Step 1: Testes (RED)** em `ThemePresetTest`: `tenPresets_oneHomeEach` (10 entradas, `layouts` distintos e = `HomeLayout.entries`), `of_returnsPresetOfThatHome`, `styleMap_hasAllSixKeys_andNamesParse` (chaves = `SettingsStore.STYLE_KEYS`; cada valor reconstrói a mesma opção via `ScreenStyles.fromPrefs(map) == styles`), `tableFromDesign` (Atual = `Set()` padrão; Pilulas = Faixa/Pilulas/Cartao/Barra/Unico/Foto), `drawerAtual_onlyInAandB`. Ajustar `HomeLayoutTest`: `tenThemes_lettersWithoutHandJ` (`"ABCDEFGIKL"`), `removedNames_fallBackToA` (`fromName("Trilho")` e `"Oito"` = `Atual`). Ajustar `OverlayStyleTest` se quebrar.
- [ ] **Step 2:** `gradlew :app:testDebugUnitTest --tests "*ThemePresetTest" --tests "*HomeLayoutTest"` → FAIL (não compila).
- [ ] **Step 3:** Implementar `ThemePreset` com a tabela do design (Atual, Dock, Coluna, Tocando, Central, Carro, Grade, Widgets, Pilulas, Vitrine); remover `Trilho`/`Oito` de `HomeLayout`, `veil()`, `HomeArrangement`, apagar `LayoutTrilho`/`LayoutOito` e `READY_LAYOUTS`; `OverlayStyle.of` sem H/J.
- [ ] **Step 4:** mesmos testes → PASS; `gradlew :app:compileDebugKotlin` verde (callers de `READY_LAYOUTS` ficam para a Task 3, então compilar só depois dela).
- [ ] **Step 5:** commit `feat(tema): ThemePreset (10 pacotes) e saída dos Homes Trilho e Oito`.

### Task 2: gravar o pacote de uma vez

**Files:** Modify `settings/SettingsStore.kt`; Test `SettingsStoreTest.kt`.

**Interfaces:**
- Produces: `suspend fun applyPreset(layoutName: String, styles: Map<String, String>)` (uma única `ds.edit`: `home_layout`, `style_*` de `STYLE_KEYS`, e `presets_applied = true`); `val presetsApplied: Flow<Boolean>` (padrão `false`).

- [ ] **Step 1 (RED):** testes `applyPreset_writesHomeAndAllStylesTogether` (depois de aplicar, `homeLayout.first() == "Grade"` e `screenStyles.first() == map`) e `presetsApplied_falseUntilApplied`.
- [ ] **Step 2:** rodar `--tests "*SettingsStoreTest"` → FAIL.
- [ ] **Step 3:** implementar os dois membros.
- [ ] **Step 4:** PASS.
- [ ] **Step 5:** commit `feat(tema): gravar pacote inteiro numa edição só`.

### Task 3: galeria única, ligação e migração

**Files:** Modify `ui/home/ThemePicker.kt` (reescrever sem abas), `ui/home/HomeScreen.kt` (`layout`+`onLayoutChange`+`onStyleChange` → `layout: HomeLayout` e `onPresetChange: (ThemePreset) -> Unit`), `ui/AppRoot.kt`, `app/src/debug/.../HomePreviewActivity.kt` se usar os parâmetros removidos.

**Interfaces:**
- Consumes: `ThemePreset`, `SettingsStore.applyPreset`, `presetsApplied`.
- Produces: `fun ThemePicker(current: ThemePreset, onPick: (ThemePreset) -> Unit, onClose: () -> Unit)`.

- [ ] **Step 1:** `ThemePicker`: 2 fileiras de 5 `ChoiceCard` (letra + label do Home, miniatura = `layout.preview`, borda de acento no `current`), rodapé "Tema: A · Atual". Alvo de cada cartão inteiro clicável.
- [ ] **Step 2:** `HomeScreen`/`AppRoot`: `onPresetChange = { scope.launch { settings.applyPreset(it.layout.name, it.styleMap()) } }`; `current = ThemePreset.of(layout)`.
- [ ] **Step 3:** migração em `AppRoot`: `LaunchedEffect(Unit)` — se `!settings.presetsApplied.first()`, aplicar `ThemePreset.of(HomeLayout.fromName(settings.homeLayout.first()))`.
- [ ] **Step 4:** `gradlew :app:compileDebugKotlin :app:compileDebugUnitTestKotlin` verde; suíte `:app:testDebugUnitTest` verde.
- [ ] **Step 5:** commit `feat(tema): galeria única com 10 pacotes e migração`.

### Task 4: debug, documentação e conferência

**Files:** Modify `app/src/debug/.../ThemeSetActivity.kt` (`--es preset <HomeLayout>` aplica o pacote), `app/CLAUDE.md` (substituir "12 temas" e "Versões das outras telas" por "10 pacotes"), `docs/INSTALL.md` só se citar a galeria.

- [ ] **Step 1:** `ThemeSetActivity`: extra `preset` → `applyPreset`.
- [ ] **Step 2:** build debug, instalar no emulador JancarCentral32, `--es preset <nome>` para cada um dos 10 e `HomePreviewActivity --ei top 66 --es size Normal|Grande|Extra`; abrir a galeria e conferir 10 cartões sem corte nos 3 tamanhos; ver Gaveta/Painel/Boas-vindas de pelo menos 3 pacotes.
- [ ] **Step 3:** atualizar `app/CLAUDE.md`; rodar a suíte completa; commit `docs/feat(tema): preset por adb e documentação`.
