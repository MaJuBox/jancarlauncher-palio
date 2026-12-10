# De 10 para 6 temas (design curto)

Data: 2026-12-06. Aprovado pelo dono na conversa ("sim").

## Intenção e porquê
O dono quer menos temas e que todos os que ficarem funcionem de verdade. Menos arranjos = menos código para manter e testar, e uma galeria mais simples de escolher. É o primeiro passo de uma auditoria de UX; as correções de botões repetidos e agrupamentos ficam para uma etapa seguinte, com plano próprio.

## Objetivos
- Ficam 6 pacotes: **A Atual, B Dock, D Tocando, E Central, F Carro, G Grade** (escolha do assistente, delegada pelo dono; baseada na estrutura dos arranjos, não no uso).
- Saem **C Coluna, I Widgets, K Pílulas, L Vitrine**.
- Cada um dos 6 conferido no emulador e funcionando.

## Não-objetivos
- Não mexer nos botões repetidos/agrupamentos (etapa seguinte).
- Não redesenhar os 6 que ficam, só corrigir o que estourar.

## Abordagens consideradas
1. **Remover de vez** o código e as opções (como já foi feito com H e J). Menos código, menos manutenção. **Escolhida.**
2. Só esconder da galeria: deixa 4 arranjos mortos que podem quebrar em silêncio. Descartada.

## Projeto
- `ThemePreset` com 6 entradas; apagar os arranjos C, I, K, L de `HomeLayouts`, `HomeLayout` (inclusive miniaturas e `veil`) e do que mais os referenciar (Gaveta "Pílulas"/"Grupos" só se ficarem sem uso, conferir antes de apagar).
- Migração de quem tinha tema removido salvo (chamada do assistente, pelo arranjo mais parecido): Coluna → Dock, Widgets → Grade, Pílulas → Atual, Vitrine → Central. Hoje `HomeLayout.fromName` manda desconhecido para o A; passa a usar este mapa antes do padrão.
- Galeria `ThemePicker`: 6 cartões, 2 fileiras de 3.
- "Funcionando" = visto no emulador a ~534 dp (`HomePreviewActivity --ei top 66`): 6 temas × Normal/Grande/Extra × claro/escuro × player (sem mídia, música, rádio, título longo), mais Gaveta, Boas-vindas e Painel de cada pacote. O que cortar ou sobrepor é corrigido. Caso já conhecido: no Extra, "km/h" e a marcha do Painel ficam cortados.

## Fica para quem constrói
Ordem das correções, quais estilos de Gaveta/Aviso/Painel ficam sem uso e podem sair, e os ajustes de medida de cada arranjo.
