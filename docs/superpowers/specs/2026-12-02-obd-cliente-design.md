# Tela OBD Cliente — design

Data: 2026-12-02. Pedido do dono: "uma tela nova para OBD Cliente, para conectar, trazer se está trazendo todos os
sensores, erros e etc" e "só o checklist do que o app usa, por enquanto". Abordagem escolhida pelo dono: **A**.

## Intenção

Simplificar a conexão do adaptador ELM327 Bluetooth. Hoje o `ObdClient` só procura, entre os aparelhos **já pareados**,
um nome que case com `OBD_NAME` (OBD, ELM, V-LINK, VEEPEAK, KONNWEI, VGATE, ICAR, CAR SCANNER). Não há tela para parear
ou escolher o adaptador; sem adaptador o Painel só diz "Adaptador OBD não pareado"; falhas são retentadas a cada 10–30 s
sem dizer o motivo. O dono quer fazer a primeira conexão e entender o que está acontecendo sem sair do launcher.

## Objetivos

1. **Conectar sem sair do app:** listar pareados, procurar novos, parear, escolher e lembrar o adaptador.
2. **Dizer o estado e o motivo** quando não conecta (Bluetooth desligado, sem permissão, adaptador não pareado,
   adaptador fora de alcance/carro desligado, ocupado por outro app, sem resposta do carro).
3. **Checklist dos sensores que o app usa**, com ✓/✗ conforme o carro informa suportar (PIDs 0100/0120/0140).
4. **Erros:** falhas do carro (scanner existente) e as últimas linhas do registro `obd`.

## Não-objetivos

- Lista ao vivo de todos os sensores / leitura de PIDs que o app não usa (dono: "por enquanto" só o checklist).
- Qualquer escrita no carro (nunca modo 04, nunca comandos `AT` de configuração além dos já usados no `INIT`).
- Mudar a tela OBD atual (Viagens · Falhas), o consumo, o custo ou os avisos de saúde.

## Anti-objetivos (falha mesmo que "funcione")

- Derrubar ou trocar o adaptador sem o dono pedir (a conexão é única e o Painel depende dela).
- Mostrar ✓ para sensor que o carro não suporta, ou número inventado.
- Pareamento que trave a tela sem saída: sempre há "Voltar" e o atalho para as Configurações de Bluetooth.

## Restrições

- Central Android 8.1 (API 27), 1024×600, tela de ~534 dp úteis; toque mínimo 44–48 px; segue o tema claro/escuro e
  o "Tamanho da interface".
- O ELM327 aceita **uma conexão só** e o `ObdClient` já a mantém sempre aberta; a tela não abre socket próprio, usa o
  `ObdClient` (e a porta exclusiva `ElmGate` para qualquer pedido avulso).
- Busca Bluetooth (`startDiscovery`) no API 27 exige localização: `ACCESS_FINE_LOCATION` já está no manifesto, mas é
  concedida por adb (`docs/INSTALL.md` §5.1). Sem ela a busca não acha nada: a tela avisa e oferece o atalho.
- **Bluetooth não é testável no emulador.** A tela e a lógica pura (estados, motivos, checklist) são testáveis; a
  busca, o pareamento e a conexão real ficam **pendentes de teste no carro** (como o resto do OBD).

## Abordagens consideradas

- **A (escolhida):** tela nova com busca e pareamento dentro do app. Resolve a primeira conexão sem sair do launcher;
  maior trabalho e mais risco no pareamento (diálogo do PIN é do Android; a central pode se comportar diferente).
- B: tela nova só com os já pareados (pareamento pelas Configurações do Android): mais simples, mas ainda manda o dono
  para fora do app na primeira vez.
- C: aba "Conexão" na tela OBD existente: menor trabalho, mas o dono pediu tela nova e a conexão ficaria atrás do Painel.
- Mitigação do risco de A: botão "Configurações de Bluetooth" sempre visível como saída.

## Desenho

**Tela:** `Screen.ObdClient` (novo item de `ui/nav/Screen.kt`; `ScreenRestore` o trata como as outras telas
secundárias: ao recriar a activity volta para a Home). Voltar → Painel. Rota `ObdClientRoute` em `ui/obdclient/`.

**Entradas:** o botão de chave inglesa do Painel continua na tela OBD (Viagens · Falhas), que ganha um botão
"Conexão" no topo; o aviso "Adaptador OBD não pareado" (`ConsumptionBlock`) vira tocável e abre esta tela.

**Blocos (de cima para baixo, rolável):**

1. **Conexão** — linha de estado grande (● verde "Conectado · V-LINK", âmbar "Conectando…", vermelho/cinza com o
   motivo) e, quando conectado, a tensão da bateria já lida (`ATRV`). Botões: **Reconectar** (acorda o laço do
   `ObdClient`), **Trocar adaptador** (esquece o escolhido).
   Lista **"Aparelhos pareados"** (nome + endereço; o escolhido marcado; toque escolhe e conecta) e botão
   **"Procurar adaptadores"** (busca ~12 s, lista os achados; toque pareia, depois escolhe). Atalho
   **"Configurações de Bluetooth"** (`Settings.ACTION_BLUETOOTH_SETTINGS`) sempre visível.
2. **Sensores** — checklist com o que o app usa: Giro (0C), Velocidade (0D), Ar admitido MAF (10) **ou** pressão do
   coletor + temp. do ar (0B+0F) para o consumo, Temperatura da água (05), Etanol % (52), e "Tensão da bateria"
   (`ATRV`, do adaptador, não do carro). ✓ = o carro disse suportar; ✗ = não suporta; "—" = ainda não conectou. O
   consumo mostra **uma** linha resumo ("Consumo: pelo MAF" / "pelo coletor" / "indisponível").
3. **Erros** — resumo das falhas (botão "Ler falhas" reaproveita o scanner e o histórico da aba Falhas; só com o
   carro parado, como hoje) e as últimas ~8 linhas do registro com tag `obd`.

**Mudanças no `ObdClient`** (somente leitura, sem mudar o que ele pede ao carro):
- Guardar e expor `Live.supported: Set<Int>` (PIDs que o carro informou; vazio = ainda não conectou).
- Novo `Live.problem: Problem?` com o motivo da última falha (enum puro: `BluetoothOff`, `NoPermission`,
  `NoAdapterChosen`, `NotPaired`, `Unreachable`, `Busy`, `NoAnswer`), preenchido onde hoje só se loga/retenta.
- Adaptador **escolhido** persistido em `SettingsStore` (endereço MAC + nome). `findAdapter()` usa o escolhido; sem
  escolha usa o nome (`OBD_NAME`) como hoje, para não quebrar quem já funciona.
- `reconnectNow()`: cancela a espera do laço (`delay`) e tenta já.

**Novo `obd/AdapterFinder`:** lista pareados, `startDiscovery`/`cancelDiscovery` com `BroadcastReceiver`
(`ACTION_FOUND`, `ACTION_DISCOVERY_FINISHED`), `createBond` e `ACTION_BOND_STATE_CHANGED`. Expõe um `StateFlow` de
resultado; a lógica de ordenar/filtrar ("parece OBD" primeiro) é função pura. A busca é desligada ao sair da tela e
nunca roda enquanto o OBD está medindo uma viagem em movimento (busca atrapalha o RFCOMM).

**Registro:** cada mudança de estado/motivo/escolha vai para o `RingLog` (`obd: ...`).

## Estados e erros (resumo)

Bluetooth desligado → botão "Ligar Bluetooth" (`ACTION_REQUEST_ENABLE`/configurações). Sem permissão de localização →
aviso com o comando de `docs/INSTALL.md` §5.1. Escolhido mas fora de alcance → "Adaptador não encontrado (carro
desligado?)" com Reconectar. Pareamento recusado/expirado → mensagem e atalho para as Configurações do Android.

## Testes

- Unitários (JVM): ordenação/filtro dos achados, mapeamento falha → `Problem` → texto, checklist a partir de
  `supported` (cada combinação MAF/MAP/IAT/RPM, etanol, água), regra de "pode buscar agora" (parado/andando),
  escolha persistida vs. nome.
- Prévia debug `ObdClientPreviewActivity` com estados falsos (`--es state connected|connecting|notpaired|btoff|noperm`,
  `--ez found true`), para conferir o visual no emulador a 1024×600 e a ~534 dp.
- **No carro (pendente):** busca acha o adaptador; pareamento com PIN (1234/0000); escolher e conectar; checklist
  confere com o que o Painel mostra; "Reconectar"; motivo certo com o carro desligado e com o Bluetooth desligado.

## Deixado para quem constrói

Textos exatos, ícones, espaçamento, ordem fina dos botões, nomes de arquivos de apoio, e como fazer o "Procurar"
mostrar progresso. Decisões minhas (não vieram do dono): o escolhido é lembrado por endereço MAC; a busca dura ~12 s;
o checklist mostra "consumo" como uma linha; o botão de entrada fica na tela OBD e no aviso do Painel.
