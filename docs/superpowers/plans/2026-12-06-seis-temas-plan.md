# De 10 para 6 temas — Plano de implementação

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Deixar a Home com 6 pacotes de tema (A Atual, B Dock, D Tocando, E Central, F Carro, G Grade), migrar quem salvou um tema removido e provar no emulador que os 6 funcionam.

**Architecture:** `HomeLayout` e `ThemePreset` perdem 4 entradas (Coluna, Widgets, Pilulas, Vitrine) e os arranjos Compose correspondentes saem de `HomeLayouts.kt`. Um mapa puro `HomeLayout.removedTarget(name)` leva o nome salvo do tema removido ao parecido; `fromName` usa o mapa na leitura e o `AppRoot` regrava o pacote inteiro (layout + 6 estilos) uma vez. A galeria passa a 2 fileiras de 3.

**Tech Stack:** Kotlin, Jetpack Compose, DataStore, JUnit4 (testes JVM em `app/src/test`), emulador `JancarCentral32` (API 27, 1024×600).

**Spec:** `docs/superpowers/specs/2026-12-06-seis-temas-design.md`

## Global Constraints

- `minSdk 27`; tudo tem de funcionar em API 27 (central ARMv7, 2 GB).
- Área útil da central ≈ 534 dp de altura (a barra da Jancar ocupa ~66 px): conferir sempre com `--ei top 66`.
- Alvos de toque ≥ 48 dp; textos e mensagens ao usuário em português.
- Sem Material3: só `foundation` + `ui` do Compose.
- Trabalhar na branch `feat/seis-temas` (nunca direto na `main`).
- Rodar testes com `.\gradlew.bat testDebugUnitTest` (Windows/PowerShell, raiz do repo).
- Mapa de migração (decisão do assistente, aprovada): Coluna → Dock, Widgets → Grade, Pilulas → Atual, Vitrine → Central. Trilho e Oito (já removidos) continuam → Atual.

## Review Focus

- Nome salvo de tema removido na abertura: não pode cair no A com estilos de outro pacote (Gaveta/Boas-vindas desencontradas). Coberto na Task 1.
- A migração é idempotente: abrir o app de novo com tema já válido não regrava nada. Task 1.
- `OverlayStyle.of` e todo `when (layout)` precisam continuar exaustivos sem as 4 entradas. Task 1 (compila ou falha).
- Estilos de Gaveta gravados que deixam de existir (`Grupos`, `Pilulas`): `ScreenStyles.fromPrefs` deve cair no padrão em vez de quebrar. Task 3.
- Galeria com 6 cartões cabe em 534 dp no tamanho Extra e o foco por D-pad percorre os 6. Task 2.
- `HomePreviewActivity --es layout Coluna` (nome removido) não pode travar. Task 4.

---

### Task 1: Tirar 4 temas, mapa de migração e regravação no AppRoot

**Files:**
- Modify: `app/src/main/java/com/rocha/jancarlauncher/ui/home/HomeLayout.kt`
- Modify: `app/src/main/java/com/rocha/jancarlauncher/ui/home/ThemePreset.kt`
- Modify: `app/src/main/java/com/rocha/jancarlauncher/ui/home/HomeLayouts.kt` (apagar `veil` e `HomeArrangement` dos 4 e as funções `LayoutColuna`, `LayoutWidgets`, `LayoutPilulas`, `LayoutVitrine`, mais peças privadas que ficarem sem uso)
- Modify: `app/src/main/java/com/rocha/jancarlauncher/overlay/OverlayStyle.kt`
- Modify: `app/src/main/java/com/rocha/jancarlauncher/ui/AppRoot.kt` (efeito de migração, ao lado do `presetsApplied`)
- Test: `app/src/test/java/com/rocha/jancarlauncher/ui/home/HomeLayoutTest.kt`, `ThemePresetTest.kt`

**Interfaces:**
- Produces: `HomeLayout.removedTarget(name: String?): HomeLayout?` (companion; devolve o tema que substitui um nome removido, `null` se o nome é válido, ausente ou desconhecido); `HomeLayout.fromName` passa a usar `removedTarget` antes do padrão A.

- [ ] **Step 1: Escrever os testes que falham.** Em `HomeLayoutTest`: `sixThemes_lettersABDEFG` (6 entradas, letras `"ABDEFG"`); `removedNames_mapToNearest` (`fromName("Coluna")==Dock`, `"Widgets"==Grade`, `"Pilulas"==Atual`, `"Vitrine"==Central`, `"Trilho"==Atual`, `"Oito"==Atual`); `removedTarget_isNullForValidOrUnknown` (`removedTarget("Dock")==null`, `removedTarget(null)==null`, `removedTarget("Qualquer")==null`, `removedTarget("Coluna")==Dock`). Em `ThemePresetTest`: trocar `tenPresets_oneHomeEach` por `sixPresets_oneHomeEach` (6), e `tableFromDesign` passa a conferir `ThemePreset.of(HomeLayout.Carro).styles == Set(Topo, Grade, Cartao, Barra, Unico, Cartoes)` em vez do Pilulas.
- [ ] **Step 2: Rodar e ver falhar.** `.\gradlew.bat testDebugUnitTest --tests "*HomeLayoutTest" --tests "*ThemePresetTest"` → falha (10 ≠ 6).
- [ ] **Step 3: Implementar.** Apagar Coluna, Widgets, Pilulas, Vitrine de `HomeLayout`, de `ThemePreset` (`Dock`, `Tocando`, `Central`, `Carro`, `Grade` e `Atual` ficam como estão) e de `OverlayStyle.of` (Cartão: Atual, Tocando, Carro; Barra: Dock; Compacto: Central, Grade). Em `HomeLayouts.kt` apagar o que os 4 usavam e remover imports mortos. Adicionar ao companion de `HomeLayout`: `removedTarget(name)` com o mapa da seção Global Constraints (Trilho e Oito → Atual) e fazer `fromName` retornar `removedTarget(name) ?: entries.firstOrNull{…} ?: Atual`.
- [ ] **Step 4: Regravar o pacote na abertura.** No `AppRoot`, novo `LaunchedEffect(Unit)` depois do da migração `presetsApplied`: lê `settings.homeLayout.first()`; se `HomeLayout.removedTarget(saved)` não for `null`, chama `settings.applyPreset(preset.layout.name, preset.styleMap())` com `preset = ThemePreset.of(alvo)`. Sem flag: depois de regravar o nome já é válido, então não roda de novo.
- [ ] **Step 5: Rodar tudo.** `.\gradlew.bat testDebugUnitTest` → todos passam; `.\gradlew.bat assembleDebug` compila (exaustividade dos `when`).
- [ ] **Step 6: Commit.** `git add -A; git commit -m "feat(temas): de 10 para 6 pacotes, com migração do tema removido"`

### Task 2: Galeria com 6 cartões

**Files:**
- Modify: `app/src/main/java/com/rocha/jancarlauncher/ui/home/ThemePicker.kt:86` (`chunked(5)` → `chunked(3)`; cartões mais largos aproveitando o espaço)

**Interfaces:**
- Consumes: `ThemePreset.entries` (6 entradas, Task 1).

- [ ] **Step 1: Implementar.** Trocar para 2 fileiras de 3, com cada cartão dividindo a largura por igual (`Modifier.weight(1f)`), miniatura maior; manter o foco por D-pad e a descrição de acessibilidade.
- [ ] **Step 2: Conferir.** `.\gradlew.bat assembleDebug` compila. A conferência visual (cabe em 534 dp nos 3 tamanhos, D-pad passa pelos 6) é a Task 4.
- [ ] **Step 3: Commit.** `git commit -am "feat(temas): galeria com 6 cartões em 2 fileiras"`

### Task 3: Tirar os estilos de Gaveta que ninguém mais usa

**Files:**
- Modify: `app/src/main/java/com/rocha/jancarlauncher/ui/theme/ScreenStyles.kt` (apagar `Drawer.Grupos` e `Drawer.Pilulas`)
- Modify: `app/src/main/java/com/rocha/jancarlauncher/ui/drawer/DrawerScreen.kt` (apagar `DrawerGrupos`, `DrawerPilulas` e os ramos `when`)
- Test: `app/src/test/java/com/rocha/jancarlauncher/ui/theme/ScreenStylesTest.kt:21`

**Interfaces:**
- Consumes: os 6 `ThemePreset` da Task 1 usam só `Drawer.Atual` (A, B) e `Drawer.Grade` (D, E, F, G).

- [ ] **Step 1: Teste que falha.** Em `ScreenStylesTest`: `droppedDrawerStyle_fallsBackToDefault` — `ScreenStyles.fromPrefs(mapOf("drawer" to "Grupos")).drawer == ScreenStyles.Drawer.Atual` (e o mesmo com `"Pilulas"`). Trocar a asserção da linha 21 que cita `Grupos` por `Grade`.
- [ ] **Step 2: Rodar e ver falhar** (ainda existe `Grupos`): `.\gradlew.bat testDebugUnitTest --tests "*ScreenStylesTest"`.
- [ ] **Step 3: Implementar.** Apagar as duas opções do enum e as telas da Gaveta que só elas usavam; `fromPrefs` já cai no padrão para nome desconhecido (confirmar lendo a função; se não cair, fazê-la cair).
- [ ] **Step 4: Rodar tudo** (`testDebugUnitTest`, `assembleDebug`) → passa.
- [ ] **Step 5: Commit.** `git commit -am "refactor(temas): remove Gaveta Grupos e Pílulas sem uso"`

### Task 4: Conferir os 6 temas no emulador e corrigir o que estourar

**Files:**
- Modify: o que a conferência apontar em `ui/home/HomeLayouts.kt`, `ui/home/Player.kt`, `ui/dash/DashScreen.kt` (caso conhecido: no tamanho Extra "km/h" e a marcha do Painel ficam cortados), `ui/welcome/WelcomeScreen.kt`, `ui/drawer/DrawerScreen.kt`
- Modify: `docs/superpowers/ledger.md` (registrar o que foi visto e o que não)

**Interfaces:**
- Consumes: `HomePreviewActivity --es layout <tema> --es media none|music|radio|long [--ez light true] [--es size Normal|Grande|Extra] --ei top 66`; `DashPreviewActivity [--es size …] [--ei top 66]`; `ThemeSetActivity --es preset <nome>`.

- [ ] **Step 1: Subir o emulador** `JancarCentral32` e instalar o debug (`.\gradlew.bat installDebug`, com `ANDROID_SERIAL` do emulador).
- [ ] **Step 2: Matriz da Home.** Para cada um de Atual, Dock, Tocando, Central, Carro, Grade: Normal/Grande/Extra em escuro com `media long` e `media none`; Grande em claro com `music` e `radio`. Capturar a tela (`adb exec-out screencap`) e olhar cada captura. Critério de passa: nada cortado, nada sobreposto, todo botão ≥ 48 dp visível, texto longo com reticências.
- [ ] **Step 3: Outras telas por pacote.** Aplicar cada pacote (`ThemeSetActivity --es preset <nome>`) e olhar a Gaveta, as Boas-vindas, o Painel (escuro e claro, com e sem dados) e a galeria (6 cartões, D-pad passa pelos 6, cabe em 534 dp nos 3 tamanhos).
- [ ] **Step 4: Casos de borda.** Abrir `HomePreviewActivity --es layout Coluna` (nome removido) e ver que cai no Dock sem travar. A regravação do pacote no `AppRoot` não dá para forçar com um tema removido já salvo (sem root não se edita o DataStore), então fica coberta só pelos testes de unidade da Task 1; anotar isso no `ledger.md` como não conferido na tela.
- [ ] **Step 5: Corrigir** cada problema achado (uma correção, um commit pequeno, `fix(temas): <o quê> no <tema>/<tamanho>`) e repetir a captura daquele caso.
- [ ] **Step 6: Registrar** no `ledger.md` a matriz feita (o que passou, o que corrigiu, o que não foi conferido, por exemplo qualquer combinação pulada).

### Task 5: Documentação e versão

**Files:**
- Modify: `app/CLAUDE.md` (seção de temas: 6 em vez de 12/10; mapa de migração; Gaveta só Atual/Grade), `app/build.gradle.kts` (versão 1.16.0, versionCode 29)
- Modify: `docs/INSTALL.md` só se citar a quantidade de temas

- [ ] **Step 1: Atualizar o `CLAUDE.md`** com a lista final, a migração e o motivo (pedido do dono, 2026-12-06: "diminuir pra 6 temas").
- [ ] **Step 2: Subir a versão** para `1.16.0` / `29`.
- [ ] **Step 3: Rodar** `.\gradlew.bat testDebugUnitTest assembleDebug` → passa.
- [ ] **Step 4: Commit.** `git commit -am "chore: versão 1.16.0 (versionCode 29), 6 temas"`
