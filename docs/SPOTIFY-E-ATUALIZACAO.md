# Spotify no Mya Car, assinatura fixa e "Ver atualização"

Estado em 2026-12-17 (versão 1.18.2, versionCode 36).

## Pacote e assinatura (instalar sem desinstalar)

- A partir da 1.18.0 o Mya Car tem pacote próprio: **`com.mya.car`** (antes `com.rocha.jancarlauncher`).
  Instala ao lado do antigo, sem precisar desinstalar; depois de conferir, o antigo pode ser removido
  (se ele for a tela inicial padrão, troque a tela inicial para o novo antes de remover o antigo).
- Configurações, fotos de carro e login da Muse do app antigo **não migram** (para o Android é outro app).
  Também resetam: permissões (Bluetooth/localização/mídia/microfone/câmera), acesso ao listener de
  notificação (cartão "tocando agora"), overlay e a escolha de tela inicial padrão — conceder de novo
  no app novo, uma vez cada.
- Assinatura **fixa**: toda versão oficial é assinada com a mesma chave, então as próximas instalam por cima.
  - A chave privada fica **fora do repositório**, em `~/workspace/mya-car-signing/mya-car.keystore`
    (+ `signing.properties` com as senhas, permissão 600). Nunca subir, nunca mandar em chat.
    **Sem essa chave não dá para atualizar por cima** — guardar cópia de segurança fora da VM.
  - Fingerprint pública da chave (para o painel do Spotify e conferência):
    - SHA-1: `F3:75:2D:C3:77:9E:D4:AF:E6:8C:9D:BA:92:81:A9:59:09:50:B2:A0`
    - SHA-256: `07:D2:34:36:0C:55:F2:20:F0:12:B9:B2:04:3D:57:6E:DB:CC:E7:5F:E9:3B:4D:90:55:5A:6B:AC:E4:2D:2C:98`
  - `app/build.gradle.kts` lê `signing.properties` (caminho padrão acima, ou `MYA_CAR_SIGNING_PROPS` /
    `-PmyaCarSigningProps=...`). Sem a chave, o release sai com assinatura de debug — só para teste,
    **não distribuir** (cada máquina tem uma chave de debug diferente e o Android recusa instalar por cima).
  - GitHub Actions: o workflow restaura a chave dos segredos do repositório
    `MYA_CAR_KEYSTORE_BASE64`, `MYA_CAR_STORE_PASSWORD`, `MYA_CAR_KEY_PASSWORD`, `MYA_CAR_KEY_ALIAS`
    (gravados fora do checkout). **Sem os segredos o workflow falha de propósito** (nunca gera APK
    debug disfarçado de oficial) e, depois de compilar, confere o SHA-256 do certificado do APK
    contra o fingerprint acima.

## "Ver atualização" (Ajustes)

- Ajustes › **Ver atualização** mostra a versão atual e procura a última release de
  `MaJuBox/jancarlauncher-palio` seguindo o redirecionamento de
  `https://github.com/MaJuBox/jancarlauncher-palio/releases/latest` e lendo a tag do `Location`
  (`.../releases/tag/vX.Y.Z`); o APK é montado pelo padrão `Mya-Car-<versão>.apk`.
  **Não usa a API pública** (`api.github.com`): ela limita por IP (403 "API rate limit exceeded")
  e a consulta falhava mesmo havendo release nova (foi o que aconteceu na 1.18.0 → 1.18.1).
  Havendo tag mais nova que a versão instalada, baixa o `.apk`, confere pacote + assinatura + versão
  (`UpdateRules.verdict`: só o mesmo app, mesma chave, versão maior) e abre a instalação do Android.
  Mensagens separadas: sem internet de verdade (sem rede ativa) × já tem a mais nova × erro ao
  consultar (tentar de novo).
- Para publicar uma atualização: subir o código, gerar o APK **assinado com a chave fixa** e criar uma
  release no GitHub com tag `v<versionName>` e o APK `Mya-Car-<versionName>.apk` anexado (um único
  `.apk`, com esse nome — o atualizador monta a URL por esse padrão).
- Na primeira vez o Android pode pedir permissão de "instalar apps desconhecidos" para o Mya Car
  (Ajustes do Android › Apps › Mya Car). Na central, uma vez por adb:
  `appops set com.mya.car REQUEST_INSTALL_PACKAGES allow`.

## Spotify dentro do Mya Car (fluxo antigo com Client ID — HISTÓRICO, substituído na 1.18.2 pelo fluxo sem ID; ver nota no fim)

- Tela **Spotify** na gaveta; o atalho de música apontando para o Spotify também abre essa tela
  (em vez de jogar o app do Spotify na frente).
- Mostra o que está tocando (capa grande, nome, artista), play/pause/próxima/anterior e as playlists
  da conta, com as músicas de cada playlist — tocar numa música toca sem sair do Mya Car.
- Quem toca é o app do Spotify em segundo plano (regra do Spotify); os comandos vão pela Web API
  oficial (OAuth PKCE, escopos de playlist e player). Escolher música/controlar pede **Premium**.
  Reserva: se a API disser que não há aparelho ativo, os controles usam a sessão de mídia do Android
  (a mesma do cartão da Home) quando ela é do Spotify.
- **Vídeo/Canvas não é liberado** para outros apps: capa grande com fundo animado dentro do Mya Car e
  botão "Abrir o Spotify" para ver o vídeo no app dele.
- Tokens ficam cifrados no AndroidKeyStore (AES-256/GCM); a senha é digitada só na página oficial do
  Spotify. Nada de token em log/relatório.

### O que falta para as playlists funcionarem: Client ID (uma vez só, pela dona da conta)

A Web API exige um Client ID de um app de desenvolvedor Spotify registrado na conta da Mayra.
O Mya Car já está pronto para receber: colar na própria tela do Spotify (fica guardado no tablet)
ou embutir no build (`-PspotifyClientId=...` / env `SPOTIFY_CLIENT_ID`).

Passo a passo (gratuito, logada ela mesma):
1. Abrir https://developer.spotify.com/dashboard e entrar com o Spotify Premium dela.
2. "Create app": nome `Mya Car`, descrição qualquer.
3. Em **Redirect URI**, colar exatamente: `myacar://spotify-callback`
4. Se pedir pacote/fingerprint (Android): pacote `com.mya.car`, SHA-1
   `F3:75:2D:C3:77:9E:D4:AF:E6:8C:9D:BA:92:81:A9:59:09:50:B2:A0`.
5. Salvar, abrir o app criado e copiar o **Client ID**.
6. No Mya Car: gaveta › Spotify › colar o Client ID › Salvar › Entrar no Spotify (login na página oficial).

Observação: app de desenvolvedor em modo de desenvolvimento atende a própria conta (e poucos usuários
cadastrados no painel); para uso pessoal da Mayra isso basta. Nas regras atuais do Spotify (fev/2026),
nesse modo as músicas só abrem em playlists **dela ou colaborativas** — playlist de outra pessoa que ela
só segue aparece na lista, mas não abre as músicas aqui dentro (tocar pelo app do Spotify continua normal).
A tela mostra até 50 playlists e as 50 primeiras músicas de cada uma.

## 1.18.1 (2026-12-17) — Muse dentro do app: fim da tela branca muda

- Relato da Mayra: Muse dentro do app só tela branca. A tela só tratava erro de rede da página
  principal; erro HTTP, erro SSL, morte do processo da página e página carregada mas vazia
  (SPA que não montou/cache preso) não geravam aviso nenhum.
- Correção em `ui/muse/MuseScreen.kt`: aviso visível "Abrindo a Muse…" com progresso; depois de
  15 s carregando, aviso de demora com "Tentar de novo" (limpa o cache e recarrega sem cache) e
  "Abrir no navegador"; erro HTTP/SSL/processo morto e página vazia (checagem de texto 4 s após
  terminar) caem no painel de erro com tentar de novo; janelas do login (window.open) são
  redirecionadas para a mesma WebView (`setSupportMultipleWindows` + `onCreateWindow`).

## 1.18.2 (2026-12-17) — "Ver atualização" sem API do GitHub

- Relato da Mayra: na 1.18.0, "Ver atualização" respondeu "sem internet ou nenhuma atualização
  publicada ainda" mesmo com a v1.18.1 publicada como Latest. Causa: o atualizador consultava
  `api.github.com/.../releases/latest`, que respondeu 403 "API rate limit exceeded" (limite por IP)
  e qualquer erro virava `null` — a mesma mensagem para tudo.
- Correção: descobrir a última versão pelo redirecionamento de `github.com/.../releases/latest`
  (Location `.../releases/tag/vX.Y.Z`, conferido ao vivo retornando v1.18.1) e montar a URL do
  asset pelo padrão `Mya-Car-<versão>.apk`; `UpdateRules.verdict` continua valendo antes de
  instalar. Erros separados na tela: sem internet × já tem a mais nova × erro ao consultar.
- Mesmo pacote 1.18.2: Muse dentro do app não declara erro enquanto carrega. Relato na 1.18.1:
  "Tentar de novo" mostrava progresso até 10% e voltava para o painel de erro — a checagem de
  página vazia aos 4s/8s (e erro HTTP/SSL/rede da página principal na hora) disparava durante o
  carregamento da SPA. Agora erro da página principal fica pendente, o conteúdo é procurado a cada
  5 s, página vazia só é declarada após 45 s com progresso 100, o percentual é o progresso real e
  limpar cache só da segunda tentativa em diante. "Tentar de novo"/"Abrir no navegador" continuam.
- Mesmo pacote 1.18.2: Spotify SEM Client ID (decisão da Mayra: "quero sem esse sistema de id
  do spotify"). A tela não pede mais cadastro de desenvolvedor: ela cola uma vez o link da
  playlist (open.spotify.com/playlist/... ou spotify:playlist:...), guardado no app; "Tocar
  minha playlist" abre o link no app do Spotify (deep link) e a música toca em segundo plano;
  capa/nome/artista e play/pause/próxima/anterior ficam no Mya Car pela sessão de mídia do
  Android (com orientação/botão para liberar o acesso a notificações se faltar, e a observação
  religa sozinha ao conceder). Botão "Abrir o Spotify"/"Escolher outra no Spotify" para trocar
  de playlist. O código OAuth/Web API continua no projeto, dormente, sem UI pedindo ID; a seção
  do Client ID acima fica só como registro histórico.
- Ainda na 1.18.2: VÁRIAS playlists salvas (nome + link colado, adicionar/remover, migração da
  playlist única anterior) e botão especial "Músicas Curtidas" (`spotify:collection:tracks`,
  reserva `https://open.spotify.com/collection/tracks`, ambos no app do Spotify). Tocar abre o
  deep link no Spotify; capa/controles pela sessão de mídia no Mya Car; "Abrir o Spotify" para
  álbuns/artistas e o resto da biblioteca. Sem Client ID na tela.
- Playlists da Mayra já prontas como botões padrão na 1.18.2 (links conferidos por ela no
  Spotify web): Músicas Curtidas, Deus, Forró, Nossa playlist n.º 3, Madrugada R&B, 🪼🪼,
  Malhar, TREINÃO DAS GATAS! e Playlist Delacruz — semeadas uma vez, remover é definitivo, adicionar outras continua.
