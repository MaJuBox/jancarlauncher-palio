# Viagens com mais dados — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A aba Viagens do OBD mostra mais dados por viagem (parado, km/L recente, melhor/pior trecho, rpm, água, bateria), um resumo Hoje/Semana/Tudo e avisos curtos.

**Architecture:** `TripRecorder` acumula as medidas novas em `TripRecord` (campos com valor padrão, JSON compatível com viagens antigas). Resumo e textos são funções puras em `TripSummary`/`TripText`. `TripsTab` só desenha.

**Tech Stack:** Kotlin, Jetpack Compose, JUnit4, org.json.

**Spec:** proposta aprovada no chat de 2026-12-06 (sem arquivo de design separado: mudança pequena).

## Global Constraints

- Texto em pt-BR, `Locale("pt","BR")`; unidades como hoje ("km/L", "km/h", "R$ 5,82").
- `TripRecorder.sample` continua compatível: parâmetros novos no fim, com padrão `null`.
- `trips.json` antigo continua abrindo (campos novos via `optX`, padrão).
- Nada novo que o OBD não leia (sem GPS, sem gráfico, sem aviso falado).
- Alvos de toque e anel de foco como o resto da tela (D-pad): `focusRing().clickable(role = ...)`.

## Review Focus

- Viagem antiga (sem campos novos) abre sem erro e mostra "—"/omite as linhas novas.
- Sem preço de combustível: resumo sem R$, sem quebrar.
- Viagem atual sem leitura de rpm/água/bateria: linha omitida, nunca "null".
- Período sem viagens (Hoje vazio): mostra "nenhuma viagem hoje", sem dividir por zero.
- Aviso "mais econômica" não aparece com poucas viagens para comparar.

---

### Task 1: TripRecord + TripRecorder acumulam as medidas novas

**Files:**
- Modify: `app/src/main/java/com/rocha/jancarlauncher/obd/TripRecorder.kt`
- Test: `app/src/test/java/com/rocha/jancarlauncher/obd/TripRecorderTest.kt`

**Interfaces:**
- Produces: `TripRecord` ganha (todos com padrão, no fim): `stoppedS: Double = 0.0`, `rpmSum: Double = 0.0`, `rpmS: Double = 0.0`, `maxCoolantC: Float? = null`, `minBatteryV: Float? = null`, `bestKml: Double? = null`, `worstKml: Double? = null`, `recentKmPerLiter: Double? = null` (esta não é gravada). Propriedades: `driveS = movingS + stoppedS`, `avgRpm: Double?` (null com `rpmS < 60`), `stoppedShare: Double?` (null com `driveS <= 0`).
- Produces: `TripRecorder.sample(elapsedMs, wallMs, speedKmh, litersPerHour, ethanol, dtS, rpm: Float? = null, coolantC: Float? = null, batteryV: Float? = null)`.

- [ ] **Step 1: testes** em `TripRecorderTest`: `stoppedTime_isCounted` (60 s a 60 km/h + 30 s a 0 → `stoppedS` 30, `driveS` 90, `stoppedShare` ≈ 1/3); `rpmCoolantBattery_areAccumulated` (rpm 2000 por 60 s e 3000 por 60 s → `avgRpm` 2500; água 80 e 92 → `maxCoolantC` 92; bateria 14,1 e 12,8 → `minBatteryV` 12,8); `segments_bestAndWorstKmPerLiter` (120 s a 60 km/h 6 L/h + 120 s a 60 km/h 3 L/h → `worstKml` ≈ 10, `bestKml` ≈ 20, tolerância 0,5); `recentKmPerLiter_followsLast5Minutes` (10 min a 6 L/h depois 6 min a 3 L/h, ambos 60 km/h → `recentKmPerLiter` ≈ 20, tolerância 0,5; a média da viagem fica entre 10 e 20).
- [ ] **Step 2:** `gradlew testDebugUnitTest --tests "*TripRecorderTest"` → falha (campos inexistentes).
- [ ] **Step 3:** implementar em `TripRecorder`: acumular `stoppedS` quando `dt` válido e velocidade 0; `rpmSum/rpmS` com `rpm` não nulo; `maxCoolantC`/`minBatteryV` (ignorar `batteryV <= 0`); janela deslizante de 300 s (`ArrayDeque` de dt, km, L) para `recentKmPerLiter` (null com < 0,02 L ou < 0,2 km); trecho de 1 km (`segKm`, `segL`) fechando em ≥ 1,0 km com ≥ 0,02 L para atualizar `bestKml`/`worstKml`. Zerar janela e trecho quando a viagem abre ou fecha.
- [ ] **Step 4:** testes passam (os antigos também).

### Task 2: TripStore grava os campos novos

**Files:**
- Modify: `app/src/main/java/com/rocha/jancarlauncher/obd/TripStore.kt`
- Test: `app/src/test/java/com/rocha/jancarlauncher/obd/TripStoreTest.kt`

**Interfaces:**
- Consumes: campos da Task 1. `recentKmPerLiter` não é gravado.

- [ ] **Step 1: testes:** `roundTripsNewFields` (registro com todos os campos novos → `list().first()` igual, exceto `recentKmPerLiter = null`); `oldFileWithoutNewFields_stillLoads` (escrever `trips.json` à mão com só s/e/m/km/l/el/max → campos novos nos padrões).
- [ ] **Step 2:** rodar → falha.
- [ ] **Step 3:** `toJson` grava `st`, `rs`, `rn`, `cw`, `bv`, `bk`, `wk` (omitir os nulos); `fromJson` lê com `optDouble`/`has`.
- [ ] **Step 4:** passam.

### Task 3: TripSummary e textos novos

**Files:**
- Create: `app/src/main/java/com/rocha/jancarlauncher/obd/TripSummary.kt`
- Modify: `app/src/main/java/com/rocha/jancarlauncher/obd/TripText.kt` (`dayDiff` e `duration` passam a `internal`)
- Test: `app/src/test/java/com/rocha/jancarlauncher/obd/TripSummaryTest.kt`, `TripTextTest.kt`

**Interfaces:**
- Produces: `enum class TripPeriod(val label: String) { Hoje("HOJE"), Semana("SEMANA"), Tudo("TUDO") }`; `data class TripSummary(count: Int, km: Double, driveS: Double, liters: Double, ethanolLiters: Double)` com `kmPerLiter: Double?` e `companion fun of(records: List<TripRecord>, period: TripPeriod, nowWallMs: Long): TripSummary` (Hoje = mesmo dia do início; Semana = 0..6 dias; Tudo = todas).
- Produces em `TripText`: `summaryTitle(p: TripPeriod, s: TripSummary): String` ("HOJE · 3 viagens", "HOJE · 1 viagem", "HOJE · nenhuma viagem"); `summaryMain(s, gasCents, ethCents): String` ("48,2 km · 1 h 12 min · R$ 21,40", R$ omitido sem preço); `summaryEfficiency(s: TripSummary, baseline: TripSummary, p: TripPeriod): String` ("média 12,8 km/L (↑ 0,6 vs. sua média)", "(↓ …)", "(na sua média)" com |Δ| < 0,05, sem parêntese em `Tudo` ou sem km/L; "média — km/L" sem dado); `recent(r): String?` ("agora 14,1 km/L (últimos 5 min)"); `stopsAndEngine(r): String?` ("parado 4 min (18%) · 2.350 rpm médio · água máx 92 °C · bateria mín 13,6 V", partes nulas omitidas, `null` se todas); `segments(r): String?` ("melhor trecho 18,2 km/L · pior 7,9 km/L", valores limitados a 99,9); `elapsed(r, nowWallMs): String` ("há 23 min", "há 1 h 05 min"); `hints(r: TripRecord, others: List<TripRecord>): List<String>` (no máximo 2, na ordem: "Mais econômica da semana" — só com ≥ 2 outras viagens com km/L nos 7 dias do início de `r` e `r` maior que todas; "Muito tempo parado" — `stoppedShare ≥ 0,30` e `driveS ≥ 600`; "Bateria chegou a 11,8 V" — `minBatteryV < 12,0`; "Água chegou a 106 °C" — `maxCoolantC ≥ 105`).

- [ ] **Step 1: testes** com as strings exatas acima (viagem de referência do `TripTextTest`, `copy` para os campos novos); `TripSummaryTest`: Hoje/Semana/Tudo filtram certo, período vazio dá `count = 0` e `kmPerLiter = null`, `driveS` de registro antigo = `movingS`.
- [ ] **Step 2:** rodar → falha.
- [ ] **Step 3:** implementar.
- [ ] **Step 4:** passam.

### Task 4: ObdClient alimenta o recorder

**Files:**
- Modify: `app/src/main/java/com/rocha/jancarlauncher/obd/ObdClient.kt:297`

- [ ] **Step 1:** passar `rpm`, `coolant` e `battery` (variáveis já lidas no ciclo) como últimos argumentos de `recorder.sample(...)`.
- [ ] **Step 2:** `gradlew compileDebugKotlin` sem erro.

### Task 5: TripsTab (resumo, cartões, expansão, relógio)

**Files:**
- Modify: `app/src/main/java/com/rocha/jancarlauncher/ui/obd/TripsTab.kt`, `ObdScreen.kt:132`

**Interfaces:**
- `TripsTab(current: TripRecord?, trips: List<TripRecord>, gasCents: Int?, ethCents: Int?)` — o relógio (`nowWallMs`) passa a ser interno: `produceState` que atualiza a cada 30 s.

- [ ] **Step 1:** `SummaryCard` no topo (só com alguma viagem): três chips Hoje/Semana/Tudo (`rememberSaveable`, `focusRing().clickable(role = Role.Tab)`, altura mínima 52 dp), título, linha principal e linha de eficiência; período vazio mostra só o título.
- [ ] **Step 2:** `TripCard` da atual: sempre aberto, com `elapsed`, `recent`, `stopsAndEngine`, `segments` e `hints` (linhas nulas omitidas).
- [ ] **Step 3:** `TripCard` das anteriores: fechado = data, `main`, `speeds`; toque abre `stopsAndEngine`, `segments` e `hints` (`rememberSaveable` por `startWallMs`).
- [ ] **Step 4:** `gradlew testDebugUnitTest assembleDebug` verdes; instalar no emulador e conferir em Normal/Grande/Extra com viagens de exemplo (arquivo `trips.json` empurrado por adb) e sem viagem.
