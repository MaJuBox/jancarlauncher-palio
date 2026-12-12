<div align="center">

# 🚗 Mya Car

**Central multimídia automotiva multimarcas, sem root, para centrais Jancar 8227L (MediaTek/Autochips AC8227L) e tablets Android — com veículos em 3D, Modo Técnico para mecânicos e a Muse no diagnóstico.**

[![Kotlin](https://img.shields.io/badge/Kotlin-2.4-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4?logo=jetpackcompose&logoColor=white)](https://developer.android.com/jetpack/compose)
[![minSdk 27](https://img.shields.io/badge/minSdk-27%20(Android%208.1)-3DDC84?logo=android&logoColor=white)](https://developer.android.com/about/versions/oreo)
[![No Root](https://img.shields.io/badge/root-n%C3%A3o%20requer-informational)](#como-funciona-sem-root)
[![Build APK](https://github.com/MaJuBox/jancarlauncher-palio/actions/workflows/build-apk.yml/badge.svg)](https://github.com/MaJuBox/jancarlauncher-palio/actions/workflows/build-apk.yml)
[![License: MIT](https://img.shields.io/badge/license-MIT-yellow.svg)](LICENSE)

<img src="docs/screenshots/home.jpg" alt="Home do Mya Car com a foto do carro e o player" width="85%">

</div>

---

## Mya Car MULTIMARCAS (novo)

Este repositório agora é o **Mya Car MULTIMARCAS**: uma central multimídia automotiva **multimarcas**, com seleção de veículos em 3D, personalização e diagnóstico automotivo profissional — **sem mudar o visual original do launcher**.

O Mya Car mantém **todas as funções do JancarLauncher original** (Home com 10 temas, Painel, tela do carro, OBD-II, viagens, player de música/rádio, cartão sobre o Android Auto, ajustes, comandos de voz) e acrescenta as funções abaixo — o original não tem tudo que o nosso tem.

### Multimarcas
- **12 marcas:** Fiat, Volkswagen, Chevrolet, Ford, Toyota, Honda, Hyundai, Renault, Nissan, Peugeot, Jeep, Mitsubishi (e outras depois).
- **Modelos:** Palio, Uno, Argo, Toro, Mobi; Gol, Fox, Polo, Jetta; Corsa, Onix, Prisma, Cruze; Ka, Fiesta, Focus, EcoSport; Corolla, Etios, Yaris; Civic, Fit, City; HB20, Creta; Sandero, Logan, Duster; e mais.
- **Seleção completa:** marca, modelo, ano, geração, versão, motorização, combustível e cor.
- **Vários veículos salvos** — dá para cadastrar mais de um carro e alternar entre eles.
- Novos modelos entram editando o catálogo, sem reconstruir o app.

### Veículos em 3D
- Visualização tridimensional do veículo selecionado: **girar, ver vários ângulos, trocar a cor da carroceria e salvar a personalização**.
- Modelo **genérico por tipo de carroceria** (hatch, sedan, SUV, picape), leve para a central — a tela avisa que é uma representação genérica, sem fingir que é o modelo exato.

### Modo Técnico (para mecânicos)
- Área independente, **protegida por PIN** (inicial `mya123`, alterável dentro do próprio Modo Técnico).
- **Proteção:** bloqueio após 5 tentativas erradas, bloqueio automático ao sair da área, e o PIN nunca aparece em relatórios, registros ou telas.
- **Diagnóstico OBD2 (ELM327 v1.5):** conectar e desconectar o adaptador, identificar o adaptador e o protocolo do veículo, ler códigos de falha (presentes, pendentes e permanentes), consultar sensores, informações da ECU, dados congelados e monitores de prontidão. **Só mostra dados efetivamente recebidos do veículo — nada inventado.**
- **Dados do motor em tempo real:** RPM, velocidade, temperatura do líquido de arrefecimento, tensão da bateria, carga do motor, pressão do coletor, temperatura do ar de admissão, posição do acelerador e informações de combustível (conforme o que cada carro/ECU disponibilizar).
- **Apagar erros após o conserto:** leitura completa → salvar o diagnóstico original → reparo → função APAGAR ERROS → confirmação → comando de limpeza → nova leitura → comparação. O sistema informa se o erro foi apagado, continua presente, voltou após a limpeza, a ECU não permitiu apagar, o adaptador não conseguiu executar ou o código é permanente. **Nunca apaga automaticamente, e apagar o código não significa que o defeito foi consertado** (o app explica isso na tela).
- **Histórico e relatórios:** cada diagnóstico fica salvo (veículo, data e hora, códigos, sensores, causas analisadas, reparos informados e resultado antes/depois). Dá para consultar diagnósticos anteriores e exportar o relatório.

### Muse integrada ao diagnóstico
- O botão **"Relatório para a Muse"** envia os dados técnicos: veículo, códigos de falha, sensores, dados congelados, sintomas, testes realizados e histórico.
- A Muse **analisa o problema e apresenta possíveis causas** (ex.: P0301 — falha de combustão no cilindro 1: vela, bobina, injetor, chicote, entrada falsa de ar, baixa compressão) e explica **quais testes confirmam ou descartam cada hipótese**, além de fazer perguntas (falha em marcha lenta? com motor frio ou quente? luz da injeção piscando?).
- A análise separa claramente: **dados confirmados** (o que o carro realmente enviou), **hipóteses** (possíveis causas) e **testes recomendados**. A Muse nunca afirma que uma peça está defeituosa só porque apareceu um código.
- **Antes e depois do reparo:** a Muse compara a leitura inicial com a nova leitura e explica o resultado (ex.: código não detectado na nova leitura é positivo, mas é preciso verificar o funcionamento e acompanhar se a falha retorna).
- A Muse **não apaga códigos nem executa comandos** no veículo por conta própria — a decisão final é sempre do mecânico.
- **Falar com a Muse dentro do app:** o atalho da Home/gaveta e o comando de voz abrem a Muse numa janela do próprio Mya Car (sem sair para o navegador, então a tela não bloqueia na conversa), com login guardado, microfone e anexo de foto; "Abrir no navegador" continua como reserva.

### Funções embutidas (tablet) e atalhos
- **No tablet, os botões da central que não existem abrem a função do Mya Car:** rádio por internet (17 estações prontas + as suas, com nome e URL), música local, vídeo local, galeria de fotos, arquivos e equalizador. Se o app da central estiver instalado, ele abre como antes.
- **Modo Auto / CarPlay continuam avisando que não estão instalados** — projeção é impossível no tablet.
- **Atalhos configuráveis (Ajustes › Atalhos):** cada botão usa a função do Mya Car, abre um app que você escolher (se não estiver instalado, abre a página dele na Play Store) ou some da gaveta/Home.

### Limites e segurança
- O OBD2 genérico não acessa todos os módulos: ABS, airbag, transmissão, imobilizador, codificações e adaptações exigem protocolos e equipamentos específicos — o app não apresenta essas funções como disponíveis quando não são.
- Não inventa dados de sensores, não executa comandos perigosos automaticamente e não altera parâmetros da ECU sem suporte específico e confirmação.

O Fiat Palio Fire 1.0 16V 2001 (variante abaixo) continua sendo o veículo inicial — agora é um dos veículos do catálogo. A especificação completa está em [`PROJETO-MYA-CAR.md`](PROJETO-MYA-CAR.md).

---

## O problema

Centrais automotivas genéricas baseadas no chip **MediaTek/Autochips AC8227L** (vendidas como Jancar, entre outras marcas) vêm travadas num padrão comum a esse tipo de hardware:

- Rodam **Android 8.1 (API 27) de verdade**, mesmo quando o firmware se anuncia como "Android 12".
- **Não têm root.** `ro.secure=1`, build `user`, boot verificado.
- **Não existe seletor de launcher** nas Configurações: o app de fábrica é fixo, cheio de ícones que boa parte dos usuários nunca usa.

O Mya Car substitui o launcher de fábrica por uma Home limpa com a foto do carro, um painel de instrumentos, diagnóstico pelo OBD-II e um player sempre à mão, **sem root**, usando só recursos padrão do Android e do ADB.

## Telas

> Capturas do emulador (1024×600 @160dpi) com dados de prévia: velocidade, música e códigos de falha são simulados.

<table>
<tr>
<td width="50%">

**Home com 10 temas prontos**
<br>Foto real do carro ao fundo, relógio, atalhos e o **player de música ou rádio** em todos os temas (⏮ ⏯ ⏭; sem nada tocando, atalhos Música · Rádio).

<img src="docs/screenshots/temas.jpg" alt="Quatro temas da Home" width="100%">

</td>
<td width="50%">

**Tema claro**
<br>Claro/escuro por toque, e modo noturno automático pelo farol do carro.

<img src="docs/screenshots/home-claro.jpg" alt="Home no tema claro" width="100%">

</td>
</tr>
<tr>
<td>

**Painel**
<br>Velocidade e giro grandes, aviso de troca por modo (DIA A DIA / BRAVO), marcha sugerida, consumo pelo OBD (agora e da viagem, com custo em R$), limite de velocidade com bipe e avisos só quando acontecem.

<img src="docs/screenshots/painel.jpg" alt="Painel de velocidade e giro" width="100%">

</td>
<td>

**Fox**
<br>O painel de instrumentos original redesenhado, com a foto do carro: faróis, setas e portas abertas seguem o carro de verdade (CAN).

<img src="docs/screenshots/fox.jpg" alt="Tela Fox com os relógios e a foto do carro" width="100%">

</td>
</tr>
<tr>
<td>

**Diagnóstico OBD: falhas**
<br>Lê os códigos da central do motor (confirmados, pendentes, permanentes) e a luz de injeção, com explicação em português. Só leitura e só com o carro parado.

<img src="docs/screenshots/obd-falhas.jpg" alt="Scanner de falhas" width="100%">

</td>
<td>

**Diagnóstico OBD: viagens**
<br>Uma viagem por ligada do carro: km, tempo, km/L, média, máxima e custo.

<img src="docs/screenshots/obd-viagens.jpg" alt="Viagens anteriores" width="100%">

</td>
</tr>
<tr>
<td>

**Por cima do Android Auto**
<br>Cartão arrastável com velocidade, giro, consumo, marcha e o player (⏮ ⏯ ⏭), sobre o AA ou o CarPlay.

<img src="docs/screenshots/overlay-aa.jpg" alt="Cartão de velocidade e player sobre o mapa" width="100%">

</td>
<td>

**Cor do Fox (por diversão)**
<br>Toque na foto e escolha uma de 10 cores: só a lataria muda, com reflexos e sombras preservados.

<img src="docs/screenshots/fox-cor.jpg" alt="Fox pintado de vermelho" width="100%">

</td>
</tr>
<tr>
<td>

**Ajustes do launcher**
<br>Atualizar sem ADB (GitHub ou pendrive), retomar a música ao ligar e relatório de erros gravado na central.

<img src="docs/screenshots/ajustes.jpg" alt="Ajustes do launcher" width="100%">

</td>
<td>

**Boas-vindas e gaveta**
<br>Boas-vindas ao ligar o carro ou acordar da suspensão; gaveta com os apps secundários.

<img src="docs/screenshots/welcome.jpg" alt="Tela de Boas-vindas" width="49%"> <img src="docs/screenshots/drawer.jpg" alt="Gaveta de apps" width="49%">

</td>
</tr>
</table>

## Variante Palio (Fiat Palio Fire 1.0 16V 2001, no tablet)

Esta variante adapta o launcher para um **Fiat Palio Fire 1.0 16V 2001 prata**, rodando num **tablet Android como launcher do carro** (minSdk 27), com os dados do carro vindos do **OBD-II por um adaptador ELM327 v1.5 (PIC18F25K80) Bluetooth** pareado com o tablet. O projeto original continua intacto para o Fox na Jancar 8227L — o Palio é uma variante do mesmo código, com os mesmos créditos MIT do autor original.

### O que muda em relação ao Fox

| Item | Fox (original) | Palio (esta variante) |
|---|---|---|
| Foto da Home e da tela do carro | VW Fox prata | Fiat Palio Fire 2001 prata (foto gerada, 3/4 frontal, sem placa) |
| Dados do painel | CAN da central (caixa Raise, VW PQ) | **Só OBD-II via ELM327** — o Palio 2001 não tem esse CAN |
| Conta-giros | Redline do Fox | Redline ~6500 rpm; potência máxima por volta de 6000 rpm |
| Sugestão de marcha | Câmbio do Fox | Câmbio C514 do Palio (1ª 4.273, 2ª 2.316, 3ª 1.520, 4ª 1.156, 5ª 0.838, diferencial 4.200, pneu 175/70 R13); troca em 4000 rpm no modo BRAVO (torque máximo 94 Nm @ 4000 rpm) |
| Tanque | 50 L | **48 L** |
| Temperatura da água | Banda "plana" do VW (75–107 °C) | Leitura linear — o painel do Palio não tem a banda plana do VW |
| Portas, faróis e setas na tela do carro | Seguem o CAN | **Somem quando não há CAN** — no tablet, esses indicadores não existem |
| Combustível | Flex (VW) | **Só gasolina** (o Fire 2001 não é flex; a gasolina brasileira é E27) |

### Uso no tablet

1. Instale o APK no tablet (`adb install -r app-debug.apk` ou pelo arquivo, permitindo "instalar apps desconhecidos").
2. Defina o launcher como início: `adb shell cmd package set-home-activity com.rocha.jancarlauncher/.MainActivity` (para voltar ao launcher original do tablet, use o comando equivalente dele — o rollback da central Jancar é `adb shell cmd package set-home-activity com.android.launcher3/com.jancar.launcher.act.ActLauncher`, veja `docs/INSTALL.md`).
3. Pareie o ELM327 no Bluetooth do tablet (o app conecta sozinho ao abrir e reconecta se cair; o status aparece na tela OBD).
4. O tablet precisa de internet para o mapa, o reconhecimento de voz e a Muse — o Wi-Fi do tablet já basta, sem hotspot do celular.

> Se o tablet for a central do carro no lugar da Jancar 8227L, os recursos de CAN da central não existem nele e o painel depende só do OBD-II: giro, velocidade, temperatura da água e consumo vêm do ELM327; portas, faróis e setas não aparecem.

### Falar com a Muse

Na Home (e na gaveta) há o atalho **"Falar com a Muse"** (ícone de microfone), que abre a Muse numa **janela dentro do próprio Mya Car** (https://muse.ai numa WebView em tela cheia), onde ela fala pelo microfone do tablet e a Muse responde — sem sair para o navegador, então a tela não apaga nem bloqueia durante a conversa. Passo a passo: toque no botão → na primeira vez, entre com a conta Muse e permita o microfone → fale → volte pelo botão voltar ou pelo X da janela. A sessão do login fica guardada (cookies) para as próximas visitas, dá para anexar foto na conversa pelo seletor de arquivos, e a barra da janela tem **"Abrir no navegador"** como reserva (o caminho antigo, com a bolha do avatar por cima do navegador).

**Não existe app nativo da Muse dentro do launcher nem assistente de voz nativo**: a janela interna é o site da Muse dentro do programa, não um componente embutido com memória própria. Não há palavra de ativação.

### Controle por voz do próprio app (em segundo plano)

Separado da Muse, o launcher tem um **botão flutuante de microfone** (pequeno, no canto inferior esquerdo) que usa o reconhecimento de voz do sistema (o tablet tem internet). Um toque, uma frase, uma ação — sem sair da tela do carro e sem abrir o navegador:

- "abrir painel" · "tocar música" · "pausar" · "próxima" · "abrir rádio" · "mostrar consumo" · "voltar à home" · "falar com a Muse" (este último abre a janela interna da Muse).

Não há palavra de ativação ("acorda, Muse") nem escuta contínua em segundo plano: o app só ouve enquanto o botão está no modo "Ouvindo…". A diferença é esta: **comandos do carro funcionam em segundo plano sem aparecer nada; conversar com a Muse abre a tela dela.**

### Avatar da Muse na tela do carro

Na janela interna da Muse, o **avatar (husky) aparece na barra superior** durante a conversa. Quando ela abre a Muse no navegador (botão "Abrir no navegador" da janela), aparece uma **bolha no canto da tela com o avatar da Muse**, com uma animação simples de pulso e balanço, como se ela estivesse ali falando. Quando a conversa termina ou ela volta ao painel, o avatar some e a Muse volta a ficar em segundo plano, sem aparecer. A animação é decorativa — o app não sabe quando a Muse está falando de verdade. A bolha usa a permissão de sobreposição de tela (`SYSTEM_ALERT_WINDOW`, a mesma do cartão sobre o Android Auto).

### Relatório para a Muse

**A Muse não tem acesso direto e ao vivo aos dados do app no tablet** — não existe conexão em tempo real entre o app e a nuvem da Muse. O que o app faz é **exportar tudo**: o botão **"Relatório para a Muse"** (nas abas Viagens e Falhas da tela OBD e em Ajustes › Carro) gera um texto com giro, velocidade, temperatura, consumo, custo, km das viagens, sensores extras e códigos de falha com explicação, e abre o compartilhamento do Android para ela enviar o arquivo para a Muse (por exemplo, pelo WhatsApp ou salvando e mandando na conversa). Aí ela manda o relatório e a Muse lê e explica tudo.

### ELM327: o que ele lê e o que ele não controla

O app lê **tudo que o ELM327 permite, só leitura**:

- Leitura rápida: velocidade, giro, temperatura da água, acelerador, consumo (MAF ou MAP + giro), etanol no combustível, bateria.
- Leitura expandida (um PID por ciclo, em rodízio): todos os PIDs padrão do modo 01 que a ECU do Palio disser suportar (nível de combustível, temperatura do ar, carga do motor, avanço de ignição, sondas lambda, pressão barométrica, temperatura do óleo etc.), mostrados na aba Falhas da tela OBD e incluídos no relatório.
- **Freeze frame** (modo 02: o código e os valores guardados no momento da falha) e **VIN** (modo 09 PID 02), quando a ECU informar — o Palio 2001 pode não informar o VIN.
- O app conecta sozinho no ELM327 ao abrir e reconecta se a conexão cair, com o status na tela OBD.

O que o ELM327 **não** faz num Palio 2001 — e o app também não:

- **Apagar códigos de falha:** só no **Modo Técnico** (PIN), com confirmação, diagnóstico salvo antes e nova leitura depois para comparar — nunca automático. Apagar o código não significa que o defeito foi consertado. Fora do Modo Técnico, o app continua só leitura.
- **Não comanda atuadores do carro**: não abre trava, não mexe em vidro, não aciona nada — só lê dados.

### Limite de velocidade: avisa, não segura o carro

Em Ajustes há um **limite de velocidade configurável (padrão 80 km/h, ajustável; abaixo de 40 = desligado)**. Ao passar do limite, o app dispara **bipe alto + voz ("Velocidade alta, passou de 80") + faixa vermelha no Painel**. A velocidade vem do OBD, com o GPS do tablet como reserva.

**Isso avisa, mas NÃO segura o carro fisicamente.** Nenhum app com ELM327 consegue cortar aceleração num Palio 2001; um limitador de verdade precisa de um aparelho instalado no carro (ligado no acelerador/combustível). Nenhum texto do app promete limitação física.

### Mapa com GPS e limite da via

A tela **Mapa** (botão no topo do Painel) mostra a posição no GPS, a velocidade e o **limite da via**, usando OpenStreetMap (osmdroid). O limite que vale segue esta ordem:

1. **Placa / dado `maxspeed` do mapa**, quando existe;
2. **Tipo da via no mapa → limite padrão do CTB (art. 61, § 1º)**, quando não há placa: via urbana de trânsito rápido 80, arterial 60, coletora 40, local 30, rodovia de pista dupla 110, rodovia de pista simples 100, estrada 60;
3. **Limite configurado pela usuária** (ex.: 80 km/h).

A tela mostra qual limite está valendo e de onde veio ("placa/mapa", "tipo da via (CTB)" ou "configurado"). O limite do CTB é um fallback por tipo de via, **não uma garantia para uma via específica — a placa sempre prevalece**. E atenção: no OpenStreetMap, `motorway`/`trunk` pode ser rodovia (110/100) ou via urbana de trânsito rápido (80); sem dado de `maxspeed`, o app usa o valor de rodovia — numa via expressa urbana sem placa no mapa, o limite configurado é o que protege. O limite da via vem do OpenStreetMap e a cobertura varia; onde não há dado, vale o configurado.

Para **navegação curva a curva, o app não tenta construir um navegador**: há botões que abrem o **Waze ou o Google Maps**, que têm navegação e limites de via mais confiáveis. O alerta sonoro/falado continua funcionando com o mapa aberto.

### Trocar o carro e a cor (biblioteca de carros)

Em Ajustes › Carro › **Biblioteca de carros** (ou pelo botão na tela do Carro):

- **Modelos prontos** embutidos no app: Palio (2001, prata), Fox (2014, prata), Gol G5 (2012, branco), Uno Vivace (2013, vermelho), Celta (2012, azul-claro) e Onix (2015, grafite). Tocar num carro já o usa na tela do Carro, na cor padrão dele.
- **Importar da galeria**: escolha outra foto de carro do tablet; o app salva a foto e gera a máscara da lataria (segmentação simples) para a troca de cor continuar funcionando. Se não conseguir separar a lataria, a troca de cor fica desligada para aquela foto e a tela avisa.
- **Trocar a cor**: o seletor de cores existente continua (prata é o padrão do Palio), agora com 13 cores (inclui rosa, roxo e verde-escuro).

**Como entra um carro novo:** a usuária fala o modelo, a cor e o ano para a Muse na conversa, a Muse gera a imagem do carro (3/4 frontal, fundo transparente, sem placa), e ela importa pela galeria — ou a imagem entra numa atualização do app. A Muse não cria o carro sozinha dentro do app offline: a criação acontece na conversa e o carro entra pela galeria/biblioteca.

## Como funciona sem root

| Recurso | Mecanismo | Precisa de root? |
|---|---|---|
| Trocar o launcher padrão | `adb shell cmd package set-home-activity` | Não |
| Abrir direto no boot | `BroadcastReceiver` em `BOOT_COMPLETED` | Não |
| Abrir Android Auto / CarPlay / Rádio / Música / Chamadas | `Intent` explícito para os apps da central | Não |
| Velocidade, giro, combustível, portas e setas | Serviço CAN da central (`com.can.activity`) por `Binder.transact`, só leitura | Não |
| Faixa e rádio tocando | Serviço de mídia da Jancar (`IMedia`) e `MediaSession` padrão | Não |
| Consumo, água, bateria e códigos de falha | Adaptador **ELM327 Bluetooth**, só PIDs padrão; apagar códigos só no Modo Técnico, com confirmação e diagnóstico salvo antes | Não |
| Cartão sobre o Android Auto | `SYSTEM_ALERT_WINDOW` + `GET_USAGE_STATS`, liberados uma vez por `appops` | Não |
| Brilho do sistema | `WRITE_SETTINGS`, liberado uma vez por `appops` | Não |
| Atualizar o app pela própria central | `REQUEST_INSTALL_PACKAGES`, liberado uma vez por `appops`; só aceita a mesma assinatura e versão mais nova | Não |

Nada lê ou grava fora da sandbox do próprio app. Existe um comando de rollback em [`docs/INSTALL.md`](docs/INSTALL.md) que devolve o launcher de fábrica.

## Instalação na central

Baixe o APK na aba [Actions](https://github.com/MaJuBox/jancarlauncher-palio/actions/workflows/build-apk.yml): escolha a execução mais recente do workflow "Build APK (Mya Car)" e baixe o artefato "mya-car-apk". O guia completo, com pré-requisitos, permissões opcionais e rollback, está em **[`docs/INSTALL.md`](docs/INSTALL.md)**.

```bash
adb connect <IP_DA_CENTRAL>:5555
adb install -r app-release.apk
adb shell cmd package set-home-activity com.rocha.jancarlauncher/.MainActivity
```

> Guarde o comando de rollback **antes** de definir o launcher como HOME. Depois da primeira instalação, as próximas versões entram por **Ajustes do launcher › Atualizar o launcher**, sem cabo.

## Status do projeto

Usado no carro do autor (Jancar 8227L num VW Fox 1.0). Validado na central: troca de HOME, boot, Home, Painel com o CAN (parado), setas, farol e o "Tocando agora" da Música da Jancar. Ainda **não conferido no carro**: consumo e diagnóstico pelo OBD, avisos de bateria, aviso de velocidade em movimento, rádio no player e os botões do player sobre o Android Auto. A lista atualizada fica em [`app/CLAUDE.md`](app/CLAUDE.md).

- [x] Home com 10 temas prontos (Home + Boas-vindas + Gaveta + Painel combinando), foto do carro e player de música ou rádio
- [x] Painel e tela Fox com dados do CAN
- [x] OBD-II: consumo, viagens, custo, bateria, água e scanner de falhas
- [x] Cartão com velocidade e player por cima do Android Auto
- [x] Ajustes: atualização sem ADB, relatório de erros, retomar a música
- [ ] Testes no carro das funções novas (ver acima)

## Stack

- **Kotlin + Jetpack Compose** (`foundation`/`ui`, sem Material); o cartão sobre o AA é uma `View` desenhada à mão.
- `minSdk 27` (Android 8.1): todo comportamento é pensado para essa API, mesmo compilando contra uma SDK mais nova.
- Desenvolvido com TDD: regras puras (consumo, avisos, códigos de falha, viagens, player, temas…) cobertas por mais de 380 testes unitários JVM (`app/src/test`).
- Prévias de debug com dados simulados para cada tela (`app/src/debug`).

## Hardware de referência

| Campo | Valor |
|---|---|
| Central | Jancar 8227L |
| Chip | MediaTek/Autochips AC8227L, ARMv7 32 bits, GPU Mali-450 |
| Android real | 8.1 (API 27) |
| RAM | 2 GB |
| Tela | 1024×600, 160 dpi |
| Carro | VW Fox 1.0 8V flex; CAN pela caixa Raise (protocolo VW PQ) |

## Build local

```bash
./gradlew assembleDebug testDebugUnitTest
```

APK gerado em `app/build/outputs/apk/debug/app-debug.apk`.

## Licença

[MIT](LICENSE) — use, modifique e redistribua livremente. As fotos do carro em `app/src/main` são do autor, com a placa apagada.
