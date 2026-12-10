# OBD Cliente Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Uma tela "OBD Cliente" para escolher, procurar, parear e conectar o adaptador ELM327, com o motivo quando não conecta, o checklist dos sensores que o app usa e os erros.

**Architecture:** A lógica vira funções puras testáveis em JVM (`obd/ObdProblem`, `SensorChecklist`, `AdapterChoice`, `Nudge`). O `ObdClient` ganha adaptador escolhido (salvo no `SettingsStore`), `supported`/`problem` no `Live` e `reconnectNow()`. `AdapterFinder` faz a busca e o pareamento Bluetooth (só Android, validado no carro). A tela (`ui/obdclient`) só desenha o que o `ObdClient` e o `AdapterFinder` expõem.

**Tech Stack:** Kotlin, Jetpack Compose (sem Material3), DataStore, coroutines/Flow, JUnit4 + `kotlinx-coroutines-test`.

**Spec:** `docs/superpowers/specs/2026-12-02-obd-cliente-design.md`

## Global Constraints

- minSdk 27 (Android 8.1); tela 1024×600, ~534 dp úteis; toque mínimo 44–48 px; segue tema claro/escuro e "Tamanho da interface".
- **Somente leitura**: nenhum comando novo ao carro (nunca modo 04); só mudam escolha do adaptador, leitura da lista de PIDs e a espera do laço.
- O ELM327 aceita **uma conexão só**: a tela nunca abre socket; usa o `ObdClient` (e `ObdClient.exclusive` para pedidos avulsos).
- A busca Bluetooth **não roda com o carro em movimento** (`ScanGate.allowed` = velocidade do OBD ≤ 3 km/h, ou desconhecida).
- Sem escolha salva, o `ObdClient` continua achando o adaptador pelo nome (`OBD_NAME`), como hoje.
- Textos da interface em português; mensagens de commit em português terminando com `Co-Authored-By: Claude Sonnet 5.5 <noreply@anthropic.com>`.
- Bluetooth real não roda no emulador: busca, pareamento e conexão ficam **pendentes de teste no carro**.

## Review Focus

- Escolhido mas já não pareado: `NotPaired`, **sem** cair em outro aparelho pelo nome (Task 3).
- Dois aparelhos com nome de OBD: o escolhido (por MAC) ganha sempre (Task 3).
- Aparelho sem nome (`name == null`): aparece pelo endereço e nunca como "parece OBD" (Task 3).
- Velocidade desconhecida (OBD desconectado) permite buscar; 4 km/h bloqueia (Task 3).
- Registro sem nenhuma linha `obd`: a tela mostra "Sem eventos", não fica vazia (Task 2).

## File Structure

| Arquivo | Responsabilidade |
|---|---|
| `obd/ObdProblem.kt` (novo) | Enum do motivo da falha + texto + mapeamento de exceção |
| `obd/SensorChecklist.kt` (novo) | Checklist (✓/✗/—) a partir dos PIDs suportados + resumo do consumo |
| `obd/AdapterChoice.kt` (novo) | Escolha do adaptador, ordenação dos achados, regra "pode buscar" |
| `obd/Nudge.kt` (novo) | Espera acordável (para `reconnectNow`) |
| `obd/AdapterFinder.kt` (novo) | Busca/pareamento Bluetooth (Android) |
| `obd/ObdLogLines.kt` (novo) | Últimas linhas `obd` do `RingLog` |
| `obd/ObdClient.kt` (alterar) | `Live.supported/problem`, adaptador escolhido, `reconnectNow()` |
| `settings/SettingsStore.kt` (alterar) | Adaptador escolhido (MAC + nome) |
| `ui/obdclient/ObdClientScreen.kt` (novo) | Tela e `ObdClientRoute` |
| `ui/nav/Screen.kt`, `ScreenRestore.kt`, `ui/AppRoot.kt` (alterar) | Nova tela na navegação |
| `ui/obd/ObdScreen.kt`, `ui/dash/ConsumptionBlock.kt` (alterar) | Pontos de entrada |
| `debug/.../ObdClientPreviewActivity.kt` + `debug/AndroidManifest.xml` | Prévia com estados falsos |

Todos os caminhos de `obd/`, `ui/`, `settings/` ficam sob `app/src/main/java/com/rocha/jancarlauncher/`; testes sob `app/src/test/java/com/rocha/jancarlauncher/`.

---

### Task 1: Motivo da falha (`ObdProblem`)

**Files:**
- Create: `obd/ObdProblem.kt`
- Test: `obd/ObdProblemTest.kt`

**Interfaces:**
- Produces: `enum class ObdProblem { BluetoothOff, NoPermission, NoAdapterChosen, NotPaired, Unreachable, Busy, NoAnswer }`; `ObdProblem.text(): String`; `ObdProblem.fromError(e: Throwable): ObdProblem`.

- [ ] **Step 1: Write the failing test** (`ObdProblemTest`)
  - `fromError_securityException_isNoPermission`: `assertEquals(ObdProblem.NoPermission, ObdProblem.fromError(SecurityException("x")))`
  - `fromError_ioExceptionOnConnect_isUnreachable`: `IOException("read failed, socket might closed or timeout")` → `Unreachable`
  - `fromError_busy_isBusy`: `IOException("Device or resource busy")` → `Busy`
  - `fromError_noAnswer_isNoAnswer`: `IllegalStateException("sem resposta do carro")` → `NoAnswer`
  - `text_isNeverBlank`: `ObdProblem.entries.all { it.text().isNotBlank() }`; e `NotPaired.text()` contém "pareado" e `BluetoothOff.text()` contém "Bluetooth".
- [ ] **Step 2: Run** `./gradlew.bat :app:testDebugUnitTest --tests "*ObdProblemTest*"` — Expected: FAIL (classe não existe).
- [ ] **Step 3: Implement** `ObdProblem` em `obd/ObdProblem.kt`; `fromError` olha o tipo (`SecurityException`) e a mensagem (contém "busy" → `Busy`; `IllegalStateException` com "sem resposta" → `NoAnswer`; qualquer outro `IOException` → `Unreachable`; resto → `Unreachable`).
- [ ] **Step 4: Run** o mesmo comando — Expected: PASS.
- [ ] **Step 5: Commit** `feat(obd): motivo da falha de conexão (ObdProblem)`.

---

### Task 2: Checklist de sensores e linhas do registro

**Files:**
- Create: `obd/SensorChecklist.kt`, `obd/ObdLogLines.kt`
- Test: `obd/SensorChecklistTest.kt`, `obd/ObdLogLinesTest.kt`

**Interfaces:**
- Consumes: constantes de `ElmProtocol` (`RPM=0x0C`, `SPEED=0x0D`, `MAF=0x10`, `MAP=0x0B`, `IAT=0x0F`, `COOLANT=0x05`, `ETHANOL=0x52`).
- Produces:
  - `enum class Mark { Yes, No, Unknown }`
  - `data class SensorRow(val label: String, val mark: Mark)`
  - `object SensorChecklist { fun rows(supported: Set<Int>, connected: Boolean, batteryV: Float?): List<SensorRow>; fun consumptionSummary(supported: Set<Int>, connected: Boolean): String }`
  - `object ObdLogLines { fun recent(lines: List<String>, max: Int = 8): List<String> }`

- [ ] **Step 1: Write the failing tests**
  - `rows_notConnected_everythingUnknown`: `rows(emptySet(), false, null)` → todas `Mark.Unknown`.
  - `rows_connectedWithMaf_marksSpeedRpmCoolantByPid`: `supported = setOf(0x0C,0x0D,0x10,0x05)`, conectado: linhas "Giro", "Velocidade", "Ar admitido (MAF)", "Temperatura da água" = `Yes`; "Etanol (%)" = `No`; "Tensão da bateria" = `Yes` com `batteryV = 14.1f` e `No` com `null`.
  - `consumptionSummary_mafWins`: com MAF → `"Consumo: pelo MAF"`; só `{0x0B,0x0F,0x0C}` → `"Consumo: pelo coletor"`; `{0x0B,0x0F}` (sem RPM) → `"Consumo: indisponível"`; desconectado → `"Consumo: —"`.
  - `recent_keepsOnlyObdTagAndLastN`: linhas `"08:00:01 obd: conectado em X"`, `"08:00:02 can: algo"`, 10 linhas `obd` → devolve só as `obd`, as 8 mais novas, em ordem cronológica.
  - `recent_noObdLines_isEmpty`: lista sem `obd` → `emptyList()` (a tela mostra "Sem eventos").
- [ ] **Step 2: Run** `--tests "*SensorChecklistTest*" --tests "*ObdLogLinesTest*"` — Expected: FAIL.
- [ ] **Step 3: Implement** as duas `object`s. "Ar admitido (MAF)" e "Tensão da bateria" ficam sempre na lista; `recent` filtra por `" obd: "` e aplica `takeLast(max)`.
- [ ] **Step 4: Run** — Expected: PASS.
- [ ] **Step 5: Commit** `feat(obd): checklist de sensores e linhas do registro`.

---

### Task 3: Escolha do adaptador e regra de busca

**Files:**
- Create: `obd/AdapterChoice.kt`
- Test: `obd/AdapterChoiceTest.kt`

**Interfaces:**
- Produces:
  - `data class Found(val name: String?, val address: String, val bonded: Boolean)` com `val looksObd: Boolean` (usa a mesma regex de `ObdClient`, movida para `AdapterChoice.OBD_NAME`; `name == null` → `false`) e `val title: String` (nome ou endereço).
  - `object AdapterChoice { val OBD_NAME: Regex; fun pick(chosenAddress: String?, bonded: List<Found>): Pick; fun order(found: List<Found>, chosenAddress: String?): List<Found>; fun canSearch(obdSpeedKmh: Float?): Boolean }`
  - `sealed interface Pick { data class Use(val device: Found) : Pick; data class Missing(val problem: ObdProblem) : Pick }`

- [ ] **Step 1: Write the failing tests**
  - `pick_chosenPresent_winsOverNameMatch`: bonded = `[Found("OBDII","AA",true), Found("V-LINK","BB",true)]`, chosen = `"BB"` → `Use(BB)`.
  - `pick_chosenNotBonded_isNotPaired_noFallback`: chosen = `"CC"`, bonded contém um "OBDII" → `Missing(NotPaired)`.
  - `pick_noChoice_firstByName`: chosen = `null` → `Use` do primeiro com nome que casa; nenhum casa → `Missing(NoAdapterChosen)`.
  - `looksObd_nullName_isFalse`; `looksObd_vlink_isTrue`.
  - `order_chosenFirst_thenLooksObd_thenBonded_thenName`: lista mista → escolhido, depois "parece OBD", depois pareados, depois o resto; aparelho sem nome usa o endereço como título e vai no fim do seu grupo.
  - `canSearch_speedRules`: `null` → `true`; `0f` → `true`; `3f` → `true`; `4f` → `false`.
- [ ] **Step 2: Run** `--tests "*AdapterChoiceTest*"` — Expected: FAIL.
- [ ] **Step 3: Implement** em `obd/AdapterChoice.kt`; `canSearch` delega a `ScanGate.allowed`/`null` (velocidade desconhecida = pode buscar). Mover `OBD_NAME` de `ObdClient` para `AdapterChoice` (a Task 4 passa a usá-lo).
- [ ] **Step 4: Run** — Expected: PASS.
- [ ] **Step 5: Commit** `feat(obd): escolha do adaptador e regra de busca`.

---

### Task 4: `Nudge` e o `ObdClient` (escolhido, `supported`, `problem`, `reconnectNow`)

**Files:**
- Create: `obd/Nudge.kt`
- Modify: `obd/ObdClient.kt` (laço em `loop()`, `findAdapter()`, `Live`, `session()`), `settings/SettingsStore.kt`
- Test: `obd/NudgeTest.kt`

**Interfaces:**
- Consumes: `ObdProblem`, `AdapterChoice`, `Found`.
- Produces:
  - `class Nudge { suspend fun wait(ms: Long); fun poke() }` — `wait` volta ao fim de `ms` ou quando `poke()` é chamado (um `poke` antes do `wait` também acorda a próxima espera).
  - `Live` ganha `val supported: Set<Int> = emptySet()` e `val problem: ObdProblem? = null`.
  - `SettingsStore`: `val obdAdapter: Flow<Pair<String, String?>?>` (MAC, nome; `null` = sem escolha), `suspend fun setObdAdapter(address: String, name: String?)`, `suspend fun clearObdAdapter()`.
  - `ObdClient`: `fun choose(address: String, name: String?)`, `fun forget()`, `fun reconnectNow()`.

- [ ] **Step 1: Write the failing test** (`NudgeTest`, `runTest`)
  - `wait_returnsAfterTimeout`: `wait(1_000)` termina com `currentTime == 1_000`.
  - `wait_returnsEarlyOnPoke`: uma corrotina chama `poke()` aos 200 ms → `wait(10_000)` volta aos 200 ms.
  - `poke_beforeWait_wakesNextWaitOnce`: `poke(); wait(10_000)` volta em 0 ms; um segundo `wait(1_000)` espera o tempo todo.
- [ ] **Step 2: Run** `--tests "*NudgeTest*"` — Expected: FAIL.
- [ ] **Step 3: Implement `Nudge`** com um `Channel<Unit>(Channel.CONFLATED)` e `withTimeoutOrNull(ms) { channel.receive() }`.
- [ ] **Step 4: Run** — Expected: PASS.
- [ ] **Step 5: `SettingsStore`** — duas chaves de string (`obd_adapter_address`, `obd_adapter_name`) no padrão das outras; `obdAdapter` devolve `null` se não há endereço.
- [ ] **Step 6: `ObdClient`** (comportamento, sem mudar nada do que é pedido ao carro):
  - `findAdapter()` passa a devolver `Pick` usando `AdapterChoice.pick(chosenAddress, bondedAsFound)` (Bluetooth desligado → `Missing(BluetoothOff)`; `SecurityException` → `Missing(NoPermission)`); o `ObdClient` guarda o escolhido lendo `settings.obdAdapter` em um `launch` dentro de `start()` (como já faz com `fuelBlend`).
  - Em `loop()`: `Missing(p)` → `_live.value = Live(Status.NoAdapter, problem = p)` e `nudge.wait(30_000)`; exceção na sessão → `problem = ObdProblem.fromError(e)` no `Live(Connecting)` seguinte; os dois `delay` viram `nudge.wait(...)`.
  - `session()` guarda `supported` e todo `Live(...)` criado nele passa `supported = supported`.
  - `choose()` salva com `setObdAdapter`, fecha o socket atual (`closeSocket()`), `nudge.poke()`; `forget()` limpa a escolha e faz o mesmo; `reconnectNow()` = `closeSocket()` + `nudge.poke()`. Cada um grava uma linha no `RingLog` (`obd: adaptador escolhido X`, `obd: reconectar agora`, `obd: escolha apagada`).
  - `ConsumptionText.status` (`ui/dash/ConsumptionBlock.kt`) continua igual, mas `NoAdapter` com `live.problem != null` mostra `live.problem.text()`.
- [ ] **Step 7: Run a suíte inteira** `./gradlew.bat :app:testDebugUnitTest` — Expected: BUILD SUCCESSFUL, 0 falhas (os testes existentes de OBD e `ConsumptionTextTest` seguem passando; ajustar `ConsumptionTextTest` só se o texto de `NoAdapter` sem `problem` mudou — não deve mudar).
- [ ] **Step 8: Commit** `feat(obd): adaptador escolhido, motivo da falha e reconectar agora`.

---

### Task 5: Busca e pareamento (`AdapterFinder`)

**Files:**
- Create: `obd/AdapterFinder.kt`

**Interfaces:**
- Consumes: `Found`, `AdapterChoice.order`.
- Produces: `class AdapterFinder(context: Context)` com
  - `val state: StateFlow<State>`; `data class State(val searching: Boolean = false, val found: List<Found> = emptyList(), val pairing: String? = null, val message: String? = null)`
  - `fun bonded(): List<Found>`; `fun startSearch()` (para sozinho em 12 s); `fun stopSearch()`; `fun pair(address: String)`; `fun release()` (desregistra o receiver).

- [ ] **Step 1: Implement** com `BluetoothAdapter.getDefaultAdapter()`, um `BroadcastReceiver` para `ACTION_FOUND`, `ACTION_DISCOVERY_FINISHED` e `ACTION_BOND_STATE_CHANGED` (registrado em `startSearch`/`pair`, desregistrado em `stopSearch`/`release`). `startSearch` sem `ACCESS_FINE_LOCATION` concedida → `message = "Sem permissão de localização: veja docs/INSTALL.md §5.1"` e não busca; Bluetooth desligado → `message = "Bluetooth desligado"`. `pair` usa `device.createBond()`; ao `BOND_BONDED` atualiza `found` (bonded = true); `BOND_NONE` depois de `BONDING` → `message = "Pareamento recusado"`. Lista de `found` sempre passa por `AdapterChoice.order`. Não chamar `startSearch` se `!AdapterChoice.canSearch(speed)` — quem decide é a tela (Task 6), o `AdapterFinder` não conhece a velocidade.
- [ ] **Step 2: Verify** `./gradlew.bat :app:compileDebugKotlin` — Expected: BUILD SUCCESSFUL. (Sem teste de unidade: depende do Bluetooth; validado no carro.)
- [ ] **Step 3: Commit** `feat(obd): busca e pareamento de adaptadores Bluetooth`.

---

### Task 6: Tela, navegação e pontos de entrada

**Files:**
- Create: `ui/obdclient/ObdClientScreen.kt`
- Modify: `ui/nav/Screen.kt`, `ui/nav/ScreenRestore.kt`, `ui/AppRoot.kt`, `ui/obd/ObdScreen.kt`, `ui/dash/ConsumptionBlock.kt`, `ui/dash/DashScreen.kt`
- Test: `ui/nav/ScreenRestoreTest.kt` (já existe: acrescentar o caso abaixo; `ScreenRestore.onRestore` é um `when` exaustivo, então o código não compila sem tratar `Screen.ObdClient`)

**Interfaces:**
- Consumes: `ObdClient.Live`, `ObdClient.choose/forget/reconnectNow`, `AdapterFinder`, `SensorChecklist`, `ObdProblem`, `ObdLogLines`, `AdapterChoice.canSearch`, `app.log.lines()`.
- Produces: `Screen.ObdClient`; `@Composable fun ObdClientRoute(onBack: () -> Unit, onOpenFaults: () -> Unit)`; `ObdScreen` ganha o parâmetro `onOpenConnection: () -> Unit = {}`; `ConsumptionBlock` ganha `onOpenConnection: () -> Unit = {}` (o texto de status vira tocável).

- [ ] **Step 1: Write the failing test** — `ScreenRestoreTest`: `Screen.ObdClient` restaurado vira `Screen.Home` (mesma regra das outras secundárias).
- [ ] **Step 2: Run** `--tests "*ScreenRestoreTest*"` — Expected: FAIL (enum sem `ObdClient`).
- [ ] **Step 3: Navegação** — adicionar `ObdClient` ao enum `Screen`; em `ScreenRestore` incluí-lo na lista que volta para Home; em `AppRoot`: Voltar de `Screen.ObdClient` → `Screen.Obd`; `Screen.ObdClient -> ObdClientRoute(onBack = { screen = Screen.Obd }, onOpenFaults = { screen = Screen.Obd })`; `Screen.Obd` recebe `onOpenConnection = { screen = Screen.ObdClient }` e o Painel passa `onOpenConnection` ao `ConsumptionBlock`.
- [ ] **Step 4: Run** o mesmo teste — Expected: PASS.
- [ ] **Step 5: Tela** `ObdClientScreen` (ver "Desenho" do spec), rolável, três blocos:
  - **Conexão:** linha de estado (`●` verde/âmbar/cinza) a partir de `live.status` + `live.problem?.text()`; tensão `live.batteryV` quando conectado; botões **Reconectar** (`obd.reconnectNow()`), **Trocar adaptador** (`obd.forget()`), **Configurações de Bluetooth** (`startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))` dentro de `try/catch ActivityNotFoundException`); lista "Aparelhos pareados" (`finder.bonded()`, toque → `obd.choose(address, name)`); botão **Procurar adaptadores** habilitado só se `AdapterChoice.canSearch(live.speedKmh)` (senão mostra "Pare o carro para procurar") e lista dos achados (toque → `finder.pair(address)`, depois `obd.choose`). `finder.release()` em `DisposableEffect`.
  - **Sensores:** `SensorChecklist.rows(live.supported, connected, live.batteryV)` + `consumptionSummary` (✓ verde, ✗ vermelho, — cinza).
  - **Erros:** botão **Ler falhas** (`onOpenFaults`, abre a aba Falhas) e `ObdLogLines.recent(app.log.lines())` (vazio → "Sem eventos").
  A rota só lê o estado do `ObdClient`/`AdapterFinder` e entrega a um composable `ObdClientContent(live, bonded, finderState, logLines, ...callbacks)` sem dependência do app, para a prévia da Task 7 reaproveitá-lo.
  Alvos de toque ≥ 48 dp; usa `JTheme`, `JancarType`, `JIconButton`/componentes já usados em `ObdScreen`.
- [ ] **Step 6: Pontos de entrada** — `ObdScreen`: botão "Conexão" no topo; `ConsumptionBlock`: a linha de status (`ConsumptionText.status`) vira `clickable { onOpenConnection() }` quando não é `null`.
- [ ] **Step 7: Verify** `./gradlew.bat :app:compileDebugKotlin` e `:app:testDebugUnitTest` — Expected: BUILD SUCCESSFUL, 0 falhas.
- [ ] **Step 8: Commit** `feat(obd): tela OBD Cliente (conexão, sensores e erros)`.

---

### Task 7: Prévia no emulador e documentação

**Files:**
- Create: `app/src/debug/java/com/rocha/jancarlauncher/ObdClientPreviewActivity.kt`
- Modify: `app/src/debug/AndroidManifest.xml` (registrar como `ObdPreviewActivity`), `app/CLAUDE.md`

**Interfaces:**
- Consumes: o composable de conteúdo da tela (extrair de `ObdClientScreen` uma função `ObdClientContent(...)` que recebe estado e callbacks, para a prévia não depender do `ObdClient` real — fazer isso já na Task 6).
- Produces: `adb shell am start -f 0x10008000 -n com.rocha.jancarlauncher/.ObdClientPreviewActivity [--es state connected|connecting|notpaired|btoff|noperm] [--ez found true] [--ez light true]`.

- [ ] **Step 1: Implement** a prévia com `Live` e `AdapterFinder.State` falsos por estado (`connected`: `supported = {0x0C,0x0D,0x10,0x05}`, `batteryV = 14.1f`; `notpaired`: `problem = NotPaired`; `btoff`: `BluetoothOff`; `noperm`: `NoPermission`; `found true`: dois achados, um "V-LINK" não pareado).
- [ ] **Step 2: Verify no emulador** — instalar (`./gradlew.bat :app:installDebug`), abrir cada `--es state` e tirar um print (`adb exec-out screencap -p`); conferir a 1024×600 (barra do Android = ~534 dp) e com o tamanho "Grande" (padrão): nada cortado, botões ≥ 48 dp, os três blocos rolam. Expected: visual correto nos 5 estados.
- [ ] **Step 3: `app/CLAUDE.md`** — acrescentar uma entrada "OBD Cliente (2026-12-02)" descrevendo a tela, as classes novas, a prévia e a lista "**No carro (pendente):**" do spec (busca acha o adaptador; pareamento com PIN 1234/0000; escolher e conectar; checklist confere com o Painel; Reconectar; motivo certo com o carro desligado e com o Bluetooth desligado).
- [ ] **Step 4: Run** a suíte inteira `./gradlew.bat :app:testDebugUnitTest --rerun-tasks` — Expected: BUILD SUCCESSFUL, 0 falhas, 0 erros.
- [ ] **Step 5: Commit** `feat(obd): prévia da tela OBD Cliente e documentação`.
