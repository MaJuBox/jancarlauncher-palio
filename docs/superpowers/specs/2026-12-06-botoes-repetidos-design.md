# Botões repetidos e agrupamento de ações (design)

Data: 2026-12-06. Etapa 2 da auditoria de UX (a etapa 1 foi "de 10 para 6 temas"). Decisões do dono na conversa: **"opção A"** (chip Ajustes abre os ajustes do launcher) e **"Manter"** (a chave inglesa do OBD fica na Home). O resto abaixo é proposta do assistente, aguardando aprovação.

## Intenção e porquê
Pedido do dono: "separar entre correções de UX/UI e botões repetidos e agrupamentos de ações para facilitar o usuário". Hoje o mesmo destino tem vários caminhos, dois botões chamados "Ajustes" fazem coisas diferentes e os ajustes do launcher ficam escondidos no painel de brilho.

## Objetivos
- Um nome, um significado: "Ajustes" na Home abre os ajustes **do launcher**.
- Cada destino com o menor número de caminhos; nada de funcionalidade perdida.
- Agrupar o que é parecido (Aparência / Carro / Sistema; OBD numa tela só).

## Não-objetivos
- Não mexer no player ocioso ("Nada tocando · Música · Rádio"): decisão do dono de 17/11, não reaberta.
- Não mexer no botão "Carro" do Painel nem na linha de status (Wi-Fi/ADB), nem padronizar os tamanhos dos botões do topo entre os temas.
- Não retirar a chave inglesa do OBD da Home (decisão do dono).

## Projeto
1. **Ajustes do launcher no chip "Ajustes".** O chip "Ajustes" da Home (e o botão de engrenagem do tema Central) abre `Screen.Settings`. Voltar leva à Home.
2. **Ajustes em 3 grupos**, nesta ordem: **Aparência** (botão "Escolher tema", Tamanho da interface) · **Carro** (OBD, Retomar a música, Teclas do volante) · **Sistema** ("Ajustes do Android" = o que o chip abria antes, Atualizar o launcher, Relatório de erros, Versão instalada). "Escolher tema" leva à Home com a galeria aberta.
3. **Painel de brilho** fica só com o brilho: saem as linhas "Escolher tema" e "Ajustes do launcher". A galeria continua abrindo segurando o botão de sol e lua.
4. **Gaveta**: sai o item "Bluetooth" (a Home já tem o atalho) e o botão de claro/escuro do cabeçalho do estilo Atual (a Home já tem).
5. **OBD numa tela só** (`Screen.Obd`), com 4 abas: **Conexão · Sensores · Viagens · Falhas**, reaproveitando o conteúdo das telas de hoje. Somem `Screen.ObdClient` e `Screen.ObdSensors` e o laço "CONEXÃO"/"Ler falhas" entre elas. Ajustes › Carro › OBD e a chave inglesa da Home abrem a mesma tela; voltar leva a quem abriu.
6. **Topo da Home** em grupos, separados por um espaço maior ou divisor: **[OBD]  [Tema · Brilho]  [Apps · Painel]  [Apagar tela]**. O "Apagar tela" fica por último e isolado, para não ser tocado por engano.

## Restrições
- Alvos de toque ≥ 48 dp; todo `startActivity` continua passando por `AppLauncher`/`SystemSettingsOpener` com tratamento de erro.
- Conferir cada um dos 6 temas a ~534 dp, nos 3 tamanhos, como na etapa 1.

## Deixado ao construtor
Como a galeria é aberta a partir dos Ajustes (evento de navegação), os nomes exatos das abas, e o espaçamento dos grupos em cada arranjo da Home.
