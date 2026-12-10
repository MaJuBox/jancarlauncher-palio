# Painel estilo Gran Turismo — design curto

Data: 2026-12-05. Pedido do dono: "desenho de quanto estou acelerando, estilo Gran Turismo; ajuste da sua melhor maneira para deixar a tela de Painel com cara de Gran Turismo". Contexto: com o carro ligado, o OBD respondeu 30 sensores; o pedal (PID 0x49) e a borboleta (0x11) estão entre eles. A tela "Sensores ao vivo" (1.14.0) já serve para analisar todos os valores com calma.

## Intenção

O Painel deve mostrar de relance **quanto o pé está pisando** e ter a leitura de um HUD de corrida, sem perder nada do que já tem. Uso dirigindo, tela de 7" (~534 dp úteis), então nada pequeno nem poluído.

## Objetivos

- **Barra vertical do acelerador** (verde, enche com o pedal) e **gráfico dos últimos 30 s** do pedal, como a telemetria do GT.
- **Barra de giro inclinada** (mantém zonas, âmbar perto da troca e pisca vermelho no ponto).
- **Marcha em quadro grande**, com a seta de sugestão de troca ao lado.
- Cores de HUD (verde do acelerador, âmbar, vermelho), mais contraste.

## Não-objetivos

- **Sem barra de freio**: o OBD não tem PID padrão de freio. Não inventar sinal.
- Home, os 10 pacotes de tema, Fox, painel sobre o AA: não mudam.
- Nenhuma escrita no carro; só PIDs padrão do modo 01.

## Anti-objetivos

- Perder avisos (SHIFT, reserva, porta), consumo/viagem/ZERAR, limite de velocidade, luzes-espia, portas, tema claro, estilos de Painel dos pacotes.
- Atrasar giro e velocidade: ambos vêm do CAN; o pedal é só mais um PID no ciclo do OBD.
- Gráfico que pesa: 30 s a 4 amostras/s = 120 pontos, desenhados num `Canvas`.

## Abordagens consideradas

- **A (escolhida):** novo PID no ciclo do `ObdClient` (`Live.throttlePct`) + histórico puro em memória (`ThrottleHistory`) + dois composables de `Canvas`. Reaproveita o laço e a porta exclusiva.
- B: ler o pedal pela tela com `readPid` (como "Sensores ao vivo"). Descartada: o Painel passaria a competir pela porta do ELM e o ciclo de consumo atrasaria.
- C: usar a carga do motor (PID 04). Descartada: não é o pé; sobe com a subida e a marcha.

## Decisões (minhas, para o dono corrigir)

- **Fonte**: pedal D (0x49) se o carro informar, senão borboleta (0x11). Medido parado: pedal 15%, borboleta 14%. O pedal VW não zera em repouso, então a barra **desconta o repouso aprendido** (menor valor visto desde que conectou, só se ≤ 25%) e reescala para 0–100.
- **Gráfico**: 30 s, 4 amostras/s, linha verde com área translúcida; some junto com a barra se o carro não informa nenhum dos dois PIDs (sem OBD = sem barra, sem espaço vazio).
- **Barra de giro** inclinada ~12°, mesmos 35 segmentos e zonas de `DashModel`; marcações de 0 a 7.
- **Cores** em `DashPalette`: acrescenta `throttle` (verde) nos dois temas.

## Fica para quem constrói

Posição exata dos blocos a 1024×534 dp nos três tamanhos de interface, claro e escuro; espessura da linha do gráfico; nomes dos composables; prévia (`DashPreviewActivity --ez obd true` com pedal e histórico falsos); atualizar `app/CLAUDE.md`; versão 1.15.0.
