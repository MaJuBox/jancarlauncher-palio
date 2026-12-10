# Próxima música do volante só funciona dentro do app de Música (PENDENTE)

Data: 2026-12-02. Estado: **investigação feita só pelo código; nada testado no carro; nenhum código alterado.**

## Sintoma (relato do dono)

Volume + e volume − funcionam em qualquer tela. Passar a música (próxima) com a tecla do volante, para a música do próprio carro (app de Música da Jancar), **só funciona na tela de Música, com o app aberto**.

## O que o código da central mostra (`../jancar-apks/ivi-services/jadx`)

- Volume é tratado direto pelo áudio da central, sem depender de app.
- Próxima segue: `KeyCodeUtil.handleNext` (`utils/KeyCodeUtil.java:724`) → `MediaCtrl.next()` → evento 8 → `MediaService.next()` (`media/MediaService.java:982`).
- `MediaService.next()` só repassa o comando se existir uma sessão aberta: `findMediaInZone(1)`, ou `mThirdPartyMedia.isOpen()`, ou `findMediaInZone(2)`. Sem sessão, não faz nada (sem erro e sem log).
- A sessão (`JancarMediaSession`) só existe depois que o app de Música chama `IMedia.open(tipo, callback, pacote)`. `JancarMediaSession.close()` (chamada por `IMedia.close` ou `clientDied`) zera o callback.
- **Hipótese (NÃO confirmada):** o app de Música chama `close` ao sair da tela, então a próxima do volante não tem para quem ir.

## Por que o launcher não resolve sozinho (ainda)

- `JancarMediaClient.next()` (`T_NEXT = 19`) cai no mesmo `MediaCtrl.next()`: sem sessão aberta, também não faz nada.
- Na medição de 2026-11-20 o broadcast do volante só trouxe "Anterior" (id 33); "Próxima" (id 32) nunca apareceu. O launcher não recebe a tecla.

## Passos para retomar

1. **Confirmar a causa** (escolher um):
   - Logcat no carro: `adb logcat -v time | findstr /i "JancarMediaSession MediaService"`; apertar próxima (a) com o app de Música aberto, (b) na Home com música tocando, (c) na tela OBD com música tocando. A linha de `JancarMediaSession.next()` só aparece quando há sessão; procurar também a linha de `close` ao sair do app de Música.
   - Ou descompilar `com.jancar.music` da central (adb pull do APK, jadx) e ver quando ele chama `IMedia.close`.
2. **Escolher a saída**, conforme o resultado:
   - Reabrir a sessão pelo launcher (ex.: play pelo `IMedia`, código 15, ou `launchApp`) sem trazer o app para a frente. Testar se isso reabre a sessão.
   - Capturar a tecla no launcher, só se o broadcast da próxima chegar (hoje não chega).
   - Deixar como está, se for limitação do app de Música da central.
3. Registrar o resultado em `docs/superpowers/ledger.md` e na memória `wheel-keys-map`.

## Regras a manter

- `JancarMediaClient` continua só com registro de callback, pedido de estado e transporte; nunca `setMediaInfo`/`setMediaState`/zonas/arquivos.
- Não registrar nada que tire o ouvinte único da MCU/CAN do app de fábrica.
