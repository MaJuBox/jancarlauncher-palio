# Pacotes de tema (10 predefinidos) — design curto

Data: 2026-12-05. Pedido do dono: "diminuir as combinações, no máximo 10 combinações pré-setadas, não quero ficar mudando cada tela não". Pedido de contexto: auditoria de temas e de alvos de toque pequenos (central 7", uso dirigindo).

## Intenção

Hoje a galeria tem 4 abas e 7 escolhas independentes (Home 12, Boas-vindas 4, Gaveta 4, aviso 2, troca BRAVO 2, "sem dados" 2, Painel claro 3) = 4.608 combinações, impossíveis de conferir a 1024×534 dp, claro/escuro, 3 tamanhos. O dono quer escolher **um pacote** e pronto. Isto **substitui** a decisão de 2026-11-15 ("o usuário clica para escolher e fique livre").

## Objetivos

- Galeria única com **10 cartões**; tocar aplica Home + as 6 variações de uma vez.
- Cada um dos 10 pacotes conferido de verdade (3 tamanhos × claro/escuro).
- Quem já tem escolha salva não fica sem tela.

## Não-objetivos

- Claro/escuro, modo noturno pelo farol, Tamanho da interface: continuam independentes (não são "tema").
- Estilo do painel sobre o AA: continua derivado do Home (`OverlayStyle.of`), sem mudança.
- Nenhum arranjo novo é desenhado; só se tiram 2 e se amarram as variações.

## Anti-objetivos

- Pacote que mistura variações que não cabem juntas (botão fora da tela, sobreposto).
- Perder a escolha atual de quem já usa o launcher.

## Abordagens consideradas

- **A (escolhida): pacote = tabela fixa** `ThemePreset` (Home + `ScreenStyles.Set`), salvo como um nome só. Menos código, nada a testar além de 10 linhas; as enums atuais viram detalhe interno.
- B: manter as 7 chaves e só mostrar presets como atalhos. Descartada: continuam as 4.608 combinações possíveis e o problema de teste fica.
- C: esconder as abas por trás de "Avançado". Descartada: o dono não quer mexer em cada tela e o custo de teste continua.

## Decisões (minhas, para o dono corrigir)

**Saem H Trilho e J Oito.** Motivo: os dois têm mais botões pequenos (trilho de 11% da largura, oito botões), justamente o problema de toque auditado. Ficam 10 Homes.

| # | Home | Boas-vindas | Gaveta | Aviso | Troca BRAVO | Sem dados | Painel claro |
|---|---|---|---|---|---|---|---|
| 1 | A Atual | Centro | Atual | Faixa | Faixa | Atual | Foto |
| 2 | B Dock | Faixa | Atual | Faixa | Faixa | Atual | Foto |
| 3 | C Coluna | Canto | Grupos | Faixa | Faixa | Atual | Foto |
| 4 | D Tocando | Centro | Grade | Cartão | Barra | Único | Cartões |
| 5 | E Central | Centro | Grade | Cartão | Faixa | Único | Liso |
| 6 | F Carro | Topo | Grade | Cartão | Barra | Único | Cartões |
| 7 | G Grade | Canto | Grade | Faixa | Faixa | Atual | Foto |
| 8 | I Widgets | Topo | Grupos | Faixa | Barra | Atual | Cartões |
| 9 | K Pílulas | Faixa | Pílulas | Cartão | Barra | Único | Foto |
| 10 | L Vitrine | Faixa | Pílulas | Faixa | Faixa | Atual | Liso |

Regra por trás: a Gaveta "Atual" (7 colunas, alvos menores) fica só em A e B; os demais usam gaveta de alvo grande (Grade, Grupos, Pílulas).

**Migração:** nova chave `preset` em `SettingsStore`. Ausente: usa o Home salvo (`homeLayout`) se ele for um dos 10, senão o pacote 1 (A). As chaves `style_*` antigas são ignoradas, não apagadas.

**Galeria:** uma tela só (sem abas), miniatura do Home de cada pacote, o escolhido marcado. Segurar o sol e "Escolher tema" continuam abrindo.

## Fica para quem constrói

Nome de exibição de cada pacote, tamanho dos cartões da galeria, remoção do código morto dos 2 Homes tirados (`HomeLayouts`, miniaturas, `HomePreviewActivity`), ajuste de `ThemeSetActivity` (debug: `--es preset N`), `OverlayStyle.of` sem H/J, testes (cada pacote tem Home + 6 variações válidos; migração; todos os 10 aparecem na galeria), atualizar `app/CLAUDE.md` e conferir os 10 na prévia a `--ei top 66` nos 3 tamanhos.
