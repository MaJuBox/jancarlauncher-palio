# Painel estilo Gran Turismo Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans (inline) to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax.

**Goal:** Painel com barra e gráfico do acelerador, barra de giro inclinada e marcha grande, no estilo Gran Turismo.

**Architecture:** O `ObdClient` lê o pedal no ciclo existente e publica `Live.throttlePct`. Duas peças puras (`ThrottleModel`, `ThrottleHistory`) normalizam e guardam 30 s. Composables de `Canvas` desenham; o `DashScreen` reorganiza o layout.

**Tech Stack:** Kotlin, Compose (Canvas), JUnit na JVM.

**Spec:** `docs/superpowers/specs/2026-12-05-painel-gran-turismo-design.md`

## Global Constraints

- Só PIDs padrão do modo 01, somente leitura; uma conexão só com o ELM327 (`ElmGate`).
- Pedal = PID `0x49` (1 byte, `d[0]*100/255`); borboleta = `0x11`.
- Área útil ~534 dp; alvos de toque ≥ 44 dp; texto em português do Brasil.
- Giro e velocidade continuam vindo do CAN (`DashModel.reading`); nada de OBD no caminho deles.
- Painel claro e estilos dos pacotes (`ScreenStyles`) continuam funcionando.

## Review Focus

- Sem pedal nem borboleta no carro: sem barra nem gráfico, layout sem buraco.
- Pedal que repousa em 15%: barra em 0% parado, 100% no fundo.
- OBD cai e volta: histórico não mostra linha esticada falsa (amostra `null` abre um vão).
- Valor fora de 0–100 ou resposta curta: não quebra (limita).
- Tema claro e 3 tamanhos de interface: nada sobreposto.

---

### Task 1: ThrottleModel e ThrottleHistory (puros)

**Files:**
- Create: `app/src/main/java/com/rocha/jancarlauncher/ui/dash/ThrottleModel.kt`
- Test: `app/src/test/java/com/rocha/jancarlauncher/ui/dash/ThrottleModelTest.kt`

**Interfaces:**
- Produces: `object ThrottleModel { fun normalize(raw: Float?, rest: Float?): Float? }` (0..100, `null` = sem dado) e `class ThrottleHistory(windowMs: Long = 30_000, maxPoints: Int = 120) { fun add(nowMs: Long, pct: Float?); fun points(nowMs: Long): List<Pair<Float, Float?>> }` (x = 0 (mais antigo)..1 (agora), y = % ou `null` = vão); `class RestLearner { fun update(raw: Float?): Float? }` (menor valor ≤ 25 visto).

- [ ] **Step 1: Testes** `normalize_restAt15_mapsTo0and100` (normalize(15,15)=0, normalize(100,15)=100, normalize(57.5,15)=50), `normalize_nullOrWildValues_clamped` (null→null; 120→100; 5 com repouso 15→0), `rest_learnsMinimumUpTo25` (valores 30, 16, 15, 18 → 15; só 40 → null), `history_dropsOlderThanWindow`, `history_nullSampleLeavesGap`, `history_capsPointCount`.
- [ ] **Step 2:** Rodar `./gradlew.bat :app:testDebugUnitTest --tests "*ThrottleModelTest"`; esperado FAIL (referência não resolvida).
- [ ] **Step 3:** Implementar os três tipos; `normalize` = `((raw-rest)/(100-rest)*100).coerceIn(0,100)`, `rest` nulo = 0.
- [ ] **Step 4:** Rodar de novo; esperado PASS.
- [ ] **Step 5:** Commit `feat(dash): modelo do acelerador e histórico de 30 s`.

### Task 2: Pedal no ciclo do ObdClient

**Files:**
- Modify: `app/src/main/java/com/rocha/jancarlauncher/obd/ElmProtocol.kt` (constantes `PEDAL = 0x49`, `THROTTLE = 0x11`, `fun percent(d: IntArray) = d[0] * 100f / 255f`)
- Modify: `app/src/main/java/com/rocha/jancarlauncher/obd/ObdClient.kt` (`Live.throttlePct: Float?` já normalizado; leitura a cada ciclo se o PID for suportado, preferindo `PEDAL`; `RestLearner` por conexão)
- Test: `app/src/test/java/com/rocha/jancarlauncher/obd/ElmProtocolTest.kt` (existente: acrescentar `percent_scalesToHundred`)

**Interfaces:** Consumes `ThrottleModel.normalize`, `RestLearner.update` da Task 1. Produces `ObdClient.Live.throttlePct`.

- [ ] **Step 1:** Teste `percent_scalesToHundred` (255→100, 0→0, 38→14,9 ±0,1).
- [ ] **Step 2:** Rodar; FAIL.
- [ ] **Step 3:** Implementar a constante, a função e a leitura no laço (`read(pedal, 1)` a cada ciclo); `throttlePct = ThrottleModel.normalize(raw, learner.update(raw))`.
- [ ] **Step 4:** Rodar `:app:testDebugUnitTest` completo; PASS.
- [ ] **Step 5:** Commit `feat(obd): lê o pedal do acelerador no ciclo`.

### Task 3: Desenhos do acelerador

**Files:**
- Create: `app/src/main/java/com/rocha/jancarlauncher/ui/dash/ThrottleUi.kt` (`ThrottleBar(pct: Float?, modifier)`, `ThrottleTrace(points: List<Pair<Float, Float?>>, modifier)`)
- Modify: `DashScreen.kt` (`DashPalette.throttle` verde: escuro `0xFF22C55E`, claro `0xFF15803D`)

**Interfaces:** Consumes Task 1 `points()`; usa `dash.throttle`, `dash.off`.

- [ ] **Step 1:** Implementar a barra (trilho `dash.off`, enchimento verde de baixo para cima, número % ao lado) e o gráfico (`Canvas`: linha + área a 18% de opacidade; vão onde `y == null`).
- [ ] **Step 2:** `./gradlew.bat :app:compileDebugKotlin`; compila.
- [ ] **Step 3:** Commit `feat(dash): barra e gráfico do acelerador`.

### Task 4: Layout GT do Painel

**Files:**
- Modify: `app/src/main/java/com/rocha/jancarlauncher/ui/dash/DashScreen.kt` (`RpmBar` inclinada com `graphicsLayer` de cisalhamento ~12°; coluna esquerda com `ThrottleBar` + velocidade; `ThrottleTrace` abaixo da velocidade; sem pedal = coluna some)
- Modify: `app/src/main/java/com/rocha/jancarlauncher/ui/dash/GearUi.kt` (`GearBadge` maior, 64 dp, fonte 40 sp)
- Modify: `DashRoute` (alimenta um `ThrottleHistory` com `obdLive.throttlePct` a 4 amostras/s)

**Interfaces:** Consumes Tasks 1–3.

- [ ] **Step 1:** Reorganizar os blocos conforme o desenho do spec, preservando avisos, consumo, ZERAR, limite, luzes e portas.
- [ ] **Step 2:** Compilar e rodar a suíte inteira; PASS.
- [ ] **Step 3:** Commit `feat(dash): Painel estilo Gran Turismo`.

### Task 5: Prévia e conferência visual

**Files:**
- Modify: `app/src/debug/java/com/rocha/jancarlauncher/DashPreviewActivity.kt` (`--ei throttle N` e histórico falso senoidal; `--ez obd true` liga ambos) e `FoxDemo.kt` se o demo do Painel precisar de pedal

- [ ] **Step 1:** Abrir a prévia no emulador `JancarCentral32` nos três tamanhos (`Normal|Grande|Extra`), claro e escuro, `--ei top 66`; capturar telas e conferir sem sobreposição, com e sem pedal.
- [ ] **Step 2:** Corrigir o que sobrepor; repetir.
- [ ] **Step 3:** Commit `test(dash): prévia do acelerador`.

### Task 6: Documentação e versão

**Files:**
- Modify: `app/CLAUDE.md` (seção "Painel estilo Gran Turismo (2026-12-05)", pedal e repouso aprendido, "não testado no carro"), `app/build.gradle.kts` (versionCode 28, versionName "1.15.0")

- [ ] **Step 1:** Escrever a seção e subir a versão.
- [ ] **Step 2:** `./gradlew.bat :app:testDebugUnitTest :app:assembleRelease`; PASS e assinatura igual à anterior.
- [ ] **Step 3:** Commit `chore: versão 1.15.0`.
