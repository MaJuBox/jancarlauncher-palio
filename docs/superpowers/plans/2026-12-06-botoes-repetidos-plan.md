# Botões repetidos e agrupamento de ações — plano

> **Para quem executa:** usar superpowers:executing-plans (nativo, nesta sessão). Passos com `- [ ]`.

**Meta:** um nome = um destino na Home/Ajustes; OBD numa tela só com abas; Ajustes do launcher em 3 grupos; Gaveta sem itens repetidos; topo da Home agrupado.

**Arquitetura:** só Compose + navegação do `AppRoot`. Parte pura testada na JVM (`ObdTab`, `ScreenRestore`, `DrawerCatalog`); o resto conferido no emulador a ~534 dp (`HomePreviewActivity --ei top 66`, 3 tamanhos).

**Spec:** `docs/superpowers/specs/2026-12-06-botoes-repetidos-design.md`

## Restrições globais
- Alvos de toque ≥ 48 dp; `startActivity` só por `AppLauncher`/`SystemSettingsOpener` (`actions.openSettings`).
- Compose sem Material; textos em português; `minSdk 27`.
- Não mexer: player ocioso, botão "Carro" do Painel, linha de status, tamanhos dos botões entre temas.

## Foco da revisão
- Voltar (botão e tecla) da tela OBD volta para quem abriu (Home ou Ajustes); nenhuma tela morta (`ObdClient`/`ObdSensors` saem do enum; estado salvo com esses nomes não pode quebrar: `ScreenRestore.restore` devolve `null`).
- Sensores ao vivo só leem o adaptador enquanto a aba Sensores está aberta (a leitura para ao trocar de aba/sair).
- 4 abas cabem no cabeçalho a 780×410 dp (Extra).
- Chip "Ajustes" e a engrenagem do tema Central abrem o mesmo destino.
- "Ajustes do Android" continua alcançável (Ajustes › Sistema).

## Arquivos
- `ui/nav/Screen.kt`, `ScreenRestore.kt`, test `ScreenRestoreTest`
- `ui/drawer/DrawerCatalog.kt`, `DrawerScreen.kt`, test `DrawerCatalogTest`
- `ui/obd/ObdScreen.kt` (4 abas), `ui/obdclient/ObdClientScreen.kt` e `ObdSensorsScreen.kt` (viram corpos de aba), test novo `ui/obd/ObdTabTest.kt`
- `ui/settings/SettingsScreen.kt` (grupos), `ObdSection.kt`, novo `ThemeSection.kt`, novo `AndroidSettingsSection.kt`
- `ui/home/HomeLayouts.kt` (`HomeParts.onOpenSettings`, topo agrupado), `HomeScreen.kt`, `BrightnessPanel.kt`
- `ui/AppRoot.kt`; previews de debug `ObdClientPreviewActivity`, `ObdPreviewActivity`

### Task 1: Gaveta sem repetidos
**Interfaces:** Produces `DrawerCatalog.entries` sem `"bluetooth"`; `DrawerScreen(isDark, gateway, actions, onBack)` sem `onToggleTheme`.
- [ ] Ajustar `DrawerCatalogTest`: `system` perde `"bluetooth"`; trocar o teste `bluetoothEntry_opensSystemSettings_andIsAlwaysAvailable` por `noBluetoothEntry` (`entries.none { it.id == "bluetooth" }`); `installedCount` esperado recalculado. Rodar: FALHA.
- [ ] Remover a entrada e `DrawerIcon.Bluetooth` (e seu mapeamento em `DrawerScreen`); remover o botão `ThemeToggle` do cabeçalho de `DrawerAtual` e o parâmetro `onToggleTheme` (e o argumento em `AppRoot` e previews de debug que chamarem). Rodar testes: PASSA.
- [ ] Commit `refactor(gaveta): tira Bluetooth e botão claro/escuro repetidos`.

### Task 2: OBD numa tela só
**Interfaces:** Produces `enum ObdTab(label)` = `Conexao("CONEXÃO"), Sensores("SENSORES"), Viagens("VIAGENS"), Falhas("FALHAS")` nessa ordem; `ObdScreen(onBack, connectionTab, sensorsTab, tripsTab, faultsTab, initialTab = ObdTab.Conexao)`; `ObdRoute(onBack)`; `ObdConnectionTab()`/`ObdSensorsTab()` (stateful) e `ObdConnectionBody(...)`/`ObdSensorsBody(...)` (puros, para a prévia).
- [ ] Teste `ObdTabTest`: ordem e rótulos das 4 abas; `ScreenRestoreTest`: `restore("ObdClient")` e `restore("ObdSensors")` = `null`, `restore("Obd")` = `Home`. FALHA.
- [ ] `Screen` perde `ObdClient`/`ObdSensors`; `ScreenRestore` ajustado; `ObdTab` com 4 valores.
- [ ] `ObdClientScreen.kt`: `ObdClientRoute` → `ObdConnectionTab` (mesma lógica de estado), corpo = cartão Conexão + "Últimos eventos do OBD" (sem botão "Ler falhas"); `ObdSensorsScreen.kt`: `ObdSensorsRoute` → `ObdSensorsTab` (laço de leitura dentro da aba), corpo = checklist "SENSORES (o que o app usa)" + frase de resumo + grade (sem botão "Ver todos"). Sem cabeçalho próprio.
- [ ] `ObdScreen`: 4 chips (padding horizontal 18 dp), sem chip "CONEXÃO" extra; `ObdRoute` monta as 4 abas.
- [ ] `AppRoot`: `Screen.Obd` único; atalho da Home e Ajustes abrem `Screen.Obd` com `obdReturn`; `BackHandler` simplificado; previews de debug atualizados (`--es tab` aceita as 4).
- [ ] Rodar testes + montar; emulador: 4 abas em Normal/Extra; Commit `refactor(obd): uma tela com quatro abas`.

### Task 3: Ajustes em 3 grupos e chip "Ajustes"
**Interfaces:** Produces `SettingsGroup(title)` (cabeçalho de grupo), `ThemeSection(themeLabel, onOpenThemes)`, `AndroidSettingsSection(onOpen)`; `HomeParts.onOpenSettings: () -> Unit`; `HomeScreen(..., openThemesRequest: Boolean = false, onThemesRequestHandled: () -> Unit = {})`; `BrightnessPanel(percent, onChange, onChangeFinished, modifier)` sem as linhas de tema/ajustes.
- [ ] `HomeParts.shortcuts["settings"]` chama `onOpenSettings` (a engrenagem do tema Central usa o mesmo item); `HomeScreen` repassa.
- [ ] `BrightnessPanel`: remover parâmetros e linhas "Escolher tema" e "Ajustes do launcher".
- [ ] `HomeScreen`: `LaunchedEffect(openThemesRequest)` abre a galeria e chama `onThemesRequestHandled`.
- [ ] `SettingsScreen`: título "Ajustes"; `SettingsGroup`; `AppRoot` monta: **Aparência** (`ThemeSection`, `UiSizeSection`) · **Carro** (`ObdSection`, `MusicResumeSection`, `WheelKeysSection`) · **Sistema** (`AndroidSettingsSection` → `actions.openSettings(SettingsActions.MAIN)`, `UpdateSection`, `CrashReportSection`) e a versão no fim. `ObdSection` vira um botão "Abrir OBD" + linha de status.
- [ ] `ThemeSection`: leva à Home com a galeria aberta (`openThemesRequest = true`).
- [ ] Montar; emulador: chip Ajustes → Ajustes › Aparência › Escolher tema → galeria; Sistema › Ajustes do Android. Commit `feat(ajustes): chip Ajustes abre os ajustes do launcher, em três grupos`.

### Task 4: Topo da Home agrupado
- [ ] `TopButtons` (horizontal e vertical): grupos [OBD] [Tema · Brilho] [Apps · Painel] [Apagar tela], 10 dp dentro do grupo e 24 dp entre grupos; arranjo E: espaço extra de 16 dp antes de "Apagar tela".
- [ ] Emulador: 6 temas × Normal/Extra (a ~534 dp), nada estoura; corrigir o que cortar. Commit `feat(home): botões do topo em grupos`.

### Task 5: Fechamento
- [ ] `./gradlew.bat testDebugUnitTest assembleDebug` verde.
- [ ] `app/CLAUDE.md` (seção "Botões repetidos e agrupamentos (2026-12-06, 1.17.0)" e ajustes onde o texto antigo contradiz: "Ajustes do launcher no painel de brilho", OBD abas), `docs/superpowers/ledger.md`, versão 1.17.0 / versionCode 30. Commit.
