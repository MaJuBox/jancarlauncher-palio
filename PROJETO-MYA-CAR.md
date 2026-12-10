# PROJETO Mya Car MULTIMARCAS

Documento do projeto — especificação da Mayra (2026-12-10) + análise de viabilidade da Muse.
Repositório: MaJuBox/jancarlauncher-palio. Base: adaptação do JancarLauncher (Rochafelip, MIT) para o Palio
(que vira UM veículo do catálogo multimarcas). Nome do projeto: **Mya Car MULTIMARCAS**.

## Objetivo

Transformar o Mya Car (baseado no JancarLauncher) em uma central multimídia automotiva multimarcas, com
seleção de veículos em 3D, personalização e diagnóstico automotivo profissional,
mantendo o visual original do launcher. Funciona inicialmente na central Jancar 8227L
(Android 8.1, API 27, 2 GB RAM, 1024×600), com arquitetura preparada para futuras
centrais Android.

## 1. Identidade visual — VEREDITO: SIM

Regra: adicionar funções sem modificar o visual atual.
- Não alterar layout principal, cores, fontes, ícones, organização, atalhos.
- Não substituir a tela inicial.
- Novas funções em telas separadas (seleção de veículo, Modo Técnico), sem interferir
  na experiência atual.

## 2. Sistema multimarcas — VEREDITO: SIM

Selecionar: marca, modelo, ano, geração, versão, motorização, combustível, cor.
Salvar vários veículos e alternar entre eles.

Marcas previstas: Fiat, Volkswagen, Chevrolet, Ford, Toyota, Honda, Hyundai,
Renault, Nissan, Peugeot, Jeep, Mitsubishi + outras depois.
Modelos previstos: Palio, Uno, Argo, Toro, Mobi; Gol, Fox, Polo, Jetta; Corsa,
Onix, Prisma, Cruze; Ka, Fiesta, Focus, EcoSport; Corolla, Etios, Yaris;
Civic, Fit, City; HB20, Creta; Sandero, Logan, Duster.

Decisão de implementação: catálogo em arquivo JSON dentro do app (ou carregável).
Novos modelos entram editando o JSON, sem reconstruir toda a aplicação.
O Palio 2001 prata continua como veículo inicial.

## 3. Veículos em 3D — VEREDITO: SIM, COM AJUSTE

- Visualização 3D, girar, vários ângulos, mudar cor da carroceria, trocar modelo,
  salvar personalização.
- Modelos otimizados para o hardware limitado da central (2 GB RAM): motor 3D
  leve (Filament/SceneView).
- AJUSTE: não é viável ter um modelo 3D exato de cada carro (seriam dezenas de
  modelos, que precisariam ser criados ou licenciados). O projeto usa UM modelo
  3D genérico por tipo de carroceria (hatch, sedan, SUV, picape), com a cor e
  os dados do modelo selecionado — e deixa claro que é uma representação
  genérica, sem fingir que é o modelo exato (a própria especificação permite isso).

## 4. Modo Técnico para mecânicos — VEREDITO: SIM

- Área independente, não modifica a tela principal.
- Acesso protegido por PIN. PIN inicial: **mya123** (armazenado de forma protegida
  — criptografado — e com opção de alteração posterior).
- Proteção contra tentativas repetidas (bloqueio temporário após erros).
- Bloqueio ao sair da área técnica, retorno à tela anterior.
- O PIN nunca aparece em relatórios ou registros.

## 5. Diagnóstico OBD2 — VEREDITO: SIM

Adaptador de referência: ELM327 v1.5 — PIC18F25K80.
- Procurar e identificar o adaptador, informar estado da conexão, identificar
  o protocolo do veículo.
- Conectar/desconectar, ler códigos de falha, consultar sensores, informações
  da ECU, erros presentes e pendentes, dados congelados (quando disponíveis),
  monitores de prontidão.
- REGRA: mostrar apenas informações efetivamente recebidas do veículo.
  Nada inventado.

## 6. Apagar erros após o conserto — VEREDITO: SIM, COM MUDANÇA EXPLÍCITA

Fluxo: conectar → leitura completa → mostrar erros → salvar diagnóstico original
→ reparo → APAGAR ERROS → confirmação → enviar comando de limpeza à ECU
(quando suportado) → nova leitura → comparar.
O sistema informa se o erro foi apagado, continua presente, voltou após a
limpeza, a ECU não permitiu apagar, o adaptador não conseguiu executar, ou o
código é permanente.
- A limpeza pode reiniciar monitores de prontidão e apagar dados congelados:
  por isso o diagnóstico anterior é sempre salvo antes.
- Apagar um código NÃO significa que o defeito foi consertado — o app explica
  isso ao mecânico. Nunca apagar erros automaticamente.

MUDANÇA EM RELAÇÃO AO ACORDO ANTERIOR: no app do Palio, apagar códigos era
proibido (somente leitura, por segurança, porque era uso pessoal). Agora o
contexto mudou: é uma ferramenta profissional para mecânicos, com confirmação,
diagnóstico salvo antes e nova leitura depois. Por isso a limpeza controlada
passa a ser permitida, só dentro do Modo Técnico e só com confirmação do mecânico.

## 7. Dados do motor em tempo real — VEREDITO: SIM

RPM, velocidade, temperatura do líquido de arrefecimento, tensão, carga do
motor, pressão do coletor, temperatura do ar de admissão, posição do
acelerador, informações de combustível e outros sensores compatíveis.
Disponibilidade depende do veículo, da ECU e do adaptador.

## 8. Integração com a Muse — VEREDITO: SIM, VIA RELATÓRIO

A Muse tem acesso aos dados do Modo Técnico (marca/modelo, ano/motorização,
códigos de falha, sensores, dados congelados, sintomas, testes, histórico).
Com isso ela analisa o problema e apresenta possíveis causas, com testes para
confirmar ou descartar cada hipótese, e perguntas adicionais (ex.: falha em
marcha lenta? com motor frio ou quente? luz da injeção piscando?).

Mecanismo: o botão "Relatório para a Muse" gera o relatório técnico e envia
por compartilhamento — a Muse analisa na conversa. A Muse NÃO tem acesso direto
ao vivo ao tablet/app e NÃO executa comandos no veículo. A decisão final é
sempre do mecânico.

A análise distingue: dados confirmados / hipóteses / testes recomendados.
A Muse nunca afirma que uma peça está defeituosa só porque apareceu um código.

Exemplo (P0301 — falha de combustão no cilindro 1): vela, bobina, injetor,
chicote, entrada falsa de ar, baixa compressão — cada uma com o teste que
confirma ou descarta.

## 9. Muse analisando antes e depois do reparo — VEREDITO: SIM

O relatório inclui a leitura antes e a leitura depois do reparo; a Muse
compara (ex.: P0301 não detectado na nova leitura = resultado positivo, mas
é preciso verificar o funcionamento e acompanhar se a falha retorna).
Também haverá comparação dentro do app.

## 10. Histórico e relatórios — VEREDITO: SIM

Cada diagnóstico salvo: veículo, data/hora, códigos, sensores, causas
analisadas pela Muse, reparos informados pelo mecânico, resultado depois do
reparo, códigos que permaneceram ou retornaram. Consulta de diagnósticos
anteriores e exportação de relatórios (compartilhar como texto/PDF).

## 11. Limites e segurança — VEREDITO: SIM

- OBD2 genérico não acessa todos os módulos de todos os veículos. ABS, airbag,
  transmissão, imobilizador, codificações e adaptações exigem protocolos e
  equipamentos específicos — o app não apresenta essas funções como disponíveis
  quando não são.
- Não inventar dados de sensores. Não executar comandos perigosos automaticamente.
- Não alterar parâmetros da ECU sem suporte específico e confirmação reforçada.
- Não apagar falhas automaticamente. Registrar sempre as limitações de comunicação.

## 12. Estrutura geral

JANCAR LAUNCHER MULTIMARCAS — interface original preservada
- Área principal: veículo 3D, multimídia, atalhos e personalização
- Modo Técnico: PIN, OBD2, falhas, sensores e relatórios
- MUSE — inteligência automotiva: analisa dados, interpreta códigos, sugere
  causas e orienta testes

## 13. Etapas de desenvolvimento

1. Preservar a interface original
2. Criar o sistema multimarcas
3. Implementar seleção e personalização 3D
4. Criar o Modo Técnico com PIN
5. Implementar conexão OBD2
6. Implementar leitura e apagamento controlado
7. Criar histórico e relatórios
8. Integrar a Muse ao diagnóstico
9. Testar com veículos e adaptadores reais
10. Validar na Jancar 8227L Android 8.1

## 14. Regras fundamentais

1. A Muse pode consultar os dados técnicos autorizados pelo Modo Técnico.
2. A Muse pode analisar os erros e sugerir possíveis causas.
3. A Muse NÃO apaga códigos nem executa comandos no veículo por conta própria.
4. O mecânico sempre tem a decisão final.
5. O visual original do launcher permanece preservado.
6. O projeto continua multimarcas.
7. Novos modelos entram sem reconstruir toda a aplicação (catálogo JSON).
8. Toda alteração preserva o funcionamento das funções existentes.
9. Histórico, arquivos, configurações e pontos de continuidade são mantidos
   (este documento + repositório) para não perder o trabalho ao trocar de
   modelo de IA ou provedor.
10. Toda funcionalidade é testada antes de ser considerada concluída.

## Pontos que dependem de teste com hardware real (não testáveis no ambiente da Muse)

- Etapas 9 e 10: testar com veículos e adaptadores reais e validar na Jancar
  8227L Android 8.1. A Muse não tem a central nem o carro aqui — a validação
  real depende da Mayra (ou de um mecânico) com o hardware.
- Desempenho do 3D na central 8227L (2 GB RAM): o modelo genérico será leve,
  mas só o teste na central confirma a fluidez.
- Cobertura de PIDs por modelo: cada carro/ECU responde a um conjunto diferente
  de sensores — o app mostra só o que o carro realmente envia.

## Estado em 2026-12-10

- Base pronta: adaptação Palio (código no repositório MaJuBox/jancarlauncher-palio).
- Erros de compilação da base corrigidos (6): GpsTracker (chamada em `LocationManager?` anulável),
  MapScreen (smart cast de propriedade delegada), AppRoot (chamada com argumento a mais +
  import `border` faltando), LibraryScreen (`LocalContext` dentro de `produceState`),
  Type.kt (`@OptIn(ExperimentalTextApi::class)` para `FontVariation`).
- **Etapas 1–8 implementadas localmente e integradas (2026-12-10), sem push:**
  - Etapa 1: Home intacta — as funções novas entram pelos Ajustes (seções "Meus veículos" e
    "Modo Técnico") e por telas separadas.
  - Etapa 2: catálogo em `assets/catalog/vehicles.json` (12 marcas, 41 modelos), seleção em
    8 passos, vários veículos salvos no DataStore, Palio 2001 prata continua o inicial.
  - Etapa 3: 4 GLBs genéricos low-poly em `assets/models/` (hatch 284, sedan 296, SUV 308,
    picape 344 triângulos, ~30 KB cada) gerados por `tools/gen_glb.py`; tela SceneView 2.3.0
    com órbita por toque e troca de cor do material "body"; aviso de representação genérica
    sempre visível.
  - Etapa 4: Modo Técnico com PIN mya123 (AES-256/GCM no AndroidKeyStore, 5 erros → bloqueio
    de 5 min, troca de PIN, bloqueio ao sair; PIN nunca em logs/relatórios).
  - Etapa 5: OBD estendido — protocolo (ATDP), confirmados (03), pendentes (07), permanentes
    (0A), freeze frame (02), prontidão (0101), sensores; só dados recebidos do veículo.
  - Etapa 6: limpeza controlada (modo 04) só no Modo Técnico, com confirmação em dois passos,
    carro parado, diagnóstico salvo antes, nova leitura e comparação (apagado / continua /
    ECU não permitiu / adaptador falhou / permanente). Nunca automática.
  - Etapa 7: histórico em `diagnoses.json` (até 50), consulta e exclusão, antes/depois.
  - Etapa 8: MuseReport estendido (seção técnica, antes/depois, histórico) + compartilhamento
    do relatório técnico; mecanismo continua sendo o envio por compartilhamento — sem acesso
    ao vivo e sem execução de comandos pela Muse.
- **NÃO compilado aqui** (sem JDK/Gradle/Android SDK na VM): o código foi revisado à mão, mas
  a compilação e os testes unitários só serão validados no GitHub Actions, quando o coordenador
  enviar. Riscos conhecidos: SceneView 2.3.0 (biblioteca com bytecode JVM 17, app usa Java 11 —
  o D8/AGP 9 normalmente aceita, mas só o build prova; linha 2.x sem manutenção; alternativa é
  a 4.18.0, que usa outra API e exigiria reescrever a tela 3D); PIN inicial `mya123` tem letras
  e o teclado da tela é numérico (há campo mascarado com o teclado do sistema); o desfecho
  RETURNED só existe comparando com o histórico, não é produzido pela limpeza; o layout de bits
  da prontidão segue o resumo público da J1979 (o documento pago da SAE não foi consultado).
- Etapas 9–10 (testes com veículos/adaptadores reais e validação na Jancar 8227L Android 8.1)
  continuam pendentes — só com hardware real, pela Mayra.
