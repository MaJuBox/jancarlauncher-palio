package com.rocha.jancarlauncher.ui.muse

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.PermissionRequest
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.rocha.jancarlauncher.launch.MUSE_URL
import com.rocha.jancarlauncher.ui.builtin.BuiltinButton
import com.rocha.jancarlauncher.ui.builtin.BuiltinMiniButton
import com.rocha.jancarlauncher.ui.components.CircuitBackdrop
import com.rocha.jancarlauncher.ui.components.JIconButton
import com.rocha.jancarlauncher.ui.components.OnPhotoSurfaces
import com.rocha.jancarlauncher.ui.icons.JIcons
import com.rocha.jancarlauncher.ui.theme.Dimens
import com.rocha.jancarlauncher.ui.theme.JTheme
import com.rocha.jancarlauncher.ui.theme.JancarType

/**
 * User-Agent de Chrome de tablet. O UA padrão da WebView traz o marcador "; wv" e o login do Google
 * costuma recusar com `disallowed_useragent`; com UA de Chrome o login tem chance de passar.
 */
private const val CHROME_TABLET_UA =
    "Mozilla/5.0 (Linux; Android 13; SM-X710) AppleWebKit/537.36 (KHTML, like Gecko) " +
        "Chrome/131.0.6778.135 Safari/537.36"

/**
 * Muse dentro do Mya Car (pedido da Mayra, 2026-12-11): https://muse.ai numa janela do próprio
 * app (WebView em tela cheia), em vez de sair para o navegador externo. Assim o Mya Car continua
 * na frente — a tela não apaga nem bloqueia durante a conversa (FLAG_KEEP_SCREEN_ON da MainActivity)
 * — e a conversa fica "dentro do programa", como ela pediu. Não é um componente nativo da Muse
 * (não existe esse SDK): é o site dela dentro da janela, com login uma vez (cookies guardados).
 *
 * Microfone/câmera da página (conversa por voz): [WebChromeClient.onPermissionRequest] concede
 * AUDIO_CAPTURE/VIDEO_CAPTURE só se o app tiver RECORD_AUDIO/CAMERA; sem a permissão, pede na hora
 * (mesmo padrão do botão "Permitir Bluetooth" da tela OBD) e concede ou nega conforme a resposta.
 * Anexar foto na conversa: [WebChromeClient.onShowFileChooser] abre o seletor de arquivos do
 * sistema. Se a página não carregar, mostra aviso em português com "Tentar de novo" e o caminho
 * antigo, "Abrir no navegador" ([onOpenInBrowser], que também liga a bolha do avatar por cima do
 * navegador). Dentro da janela o avatar aparece na barra superior — a bolha de sobreposição não
 * aparece aqui porque o app está na frente (ver overlay/MuseOverlay) e assim nada cobre a conversa.
 */
@Composable
fun MuseRoute(onBack: () -> Unit, onOpenInBrowser: () -> Unit) {
    val context = LocalContext.current
    val c = JTheme.colors
    var progress by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var pageError by remember { mutableStateOf(false) }

    fun hasPermission(permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    /** Recursos da página que o app pode conceder agora (só áudio/vídeo, e só com a permissão do Android). */
    fun grantable(request: PermissionRequest): Array<String> = request.resources.filter { resource ->
        (resource == PermissionRequest.RESOURCE_AUDIO_CAPTURE && hasPermission(Manifest.permission.RECORD_AUDIO)) ||
            (resource == PermissionRequest.RESOURCE_VIDEO_CAPTURE && hasPermission(Manifest.permission.CAMERA))
    }.toTypedArray()

    // Pedido de microfone/câmera da página aguardando a resposta da permissão do Android.
    var pendingPermission by remember { mutableStateOf<PermissionRequest?>(null) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        val request = pendingPermission
        pendingPermission = null
        if (request != null) {
            val allowed = grantable(request)
            if (allowed.isEmpty()) request.deny() else request.grant(allowed)
        }
    }

    fun handlePermissionRequest(request: PermissionRequest) {
        val wanted = request.resources.filter {
            it == PermissionRequest.RESOURCE_AUDIO_CAPTURE || it == PermissionRequest.RESOURCE_VIDEO_CAPTURE
        }
        if (wanted.isEmpty()) {
            request.deny()
            return
        }
        val missing = mutableListOf<String>()
        if (PermissionRequest.RESOURCE_AUDIO_CAPTURE in wanted && !hasPermission(Manifest.permission.RECORD_AUDIO)) {
            missing += Manifest.permission.RECORD_AUDIO
        }
        if (PermissionRequest.RESOURCE_VIDEO_CAPTURE in wanted && !hasPermission(Manifest.permission.CAMERA)) {
            missing += Manifest.permission.CAMERA
        }
        if (missing.isEmpty()) {
            request.grant(grantable(request))
        } else {
            pendingPermission?.deny()
            pendingPermission = request
            permissionLauncher.launch(missing.toTypedArray())
        }
    }

    // Seletor de arquivos da página (anexar foto na conversa).
    var fileCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
    val fileLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        val callback = fileCallback
        fileCallback = null
        callback?.onReceiveValue(if (uris.isEmpty()) null else uris.toTypedArray())
    }

    val webView = remember {
        // Cookies: a sessão do login precisa sobreviver entre visitas (inclusive cookies de terceiros,
        // que o login usa). Sem isto ela teria que entrar de novo toda vez.
        CookieManager.getInstance().setAcceptCookie(true)
        WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                @Suppress("DEPRECATION")
                databaseEnabled = true
                userAgentString = CHROME_TABLET_UA
                useWideViewPort = true
                loadWithOverviewMode = true
                // Resposta por voz da Muse pode tocar sem toque na página.
                mediaPlaybackRequiresUserGesture = false
                javaScriptCanOpenWindowsAutomatically = true
                builtInZoomControls = true
                displayZoomControls = false
            }
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                    val scheme = request.url.scheme?.lowercase()
                    // Tudo que é página (muse.ai, login etc.) fica dentro da janela.
                    if (scheme == "http" || scheme == "https" || scheme == "about" ||
                        scheme == "data" || scheme == "blob"
                    ) {
                        return false
                    }
                    // Links de outros apps (intent:, tel: etc.): tenta abrir fora; se não der, ignora
                    // em vez de mostrar a página de erro da WebView.
                    return try {
                        context.startActivity(Intent(Intent.ACTION_VIEW, request.url))
                        true
                    } catch (e: ActivityNotFoundException) {
                        true
                    } catch (e: RuntimeException) {
                        true
                    }
                }

                override fun onPageStarted(view: WebView, url: String?, favicon: android.graphics.Bitmap?) {
                    loading = true
                    pageError = false
                }

                override fun onPageFinished(view: WebView, url: String?) {
                    loading = false
                    // Grava os cookies na hora: se o processo morrer, o login não se perde.
                    CookieManager.getInstance().flush()
                }

                override fun onReceivedError(
                    view: WebView,
                    request: WebResourceRequest,
                    error: WebResourceError,
                ) {
                    // Só erro da página principal vira aviso; imagem/script que falhou não bloqueia a conversa.
                    if (request.isForMainFrame) {
                        loading = false
                        pageError = true
                    }
                }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onProgressChanged(view: WebView, newProgress: Int) {
                    progress = newProgress
                    if (newProgress in 1..99) loading = true
                }

                override fun onPermissionRequest(request: PermissionRequest) {
                    handlePermissionRequest(request)
                }

                override fun onShowFileChooser(
                    view: WebView,
                    callback: ValueCallback<Array<Uri>>,
                    params: FileChooserParams?,
                ): Boolean {
                    fileCallback?.onReceiveValue(null)
                    fileCallback = callback
                    val mime = params?.acceptTypes?.firstOrNull { it.isNotBlank() && it.contains('/') } ?: "*/*"
                    return try {
                        fileLauncher.launch(mime)
                        true
                    } catch (e: RuntimeException) {
                        try {
                            fileLauncher.launch("*/*")
                            true
                        } catch (e2: RuntimeException) {
                            fileCallback = null
                            callback.onReceiveValue(null)
                            false
                        }
                    }
                }
            }
            loadUrl(MUSE_URL)
        }
    }

    // Ciclo de vida da WebView: pausa com o app em segundo plano e destrói ao sair da tela
    // (sem vazar a janela nem continuar tocando áudio escondida).
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { webView.onPause() }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { webView.onResume() }
    DisposableEffect(webView) {
        onDispose {
            pendingPermission?.deny()
            fileCallback?.onReceiveValue(null)
            webView.stopLoading()
            webView.destroy()
        }
    }

    fun backOrClose() {
        if (webView.canGoBack()) webView.goBack() else onBack()
    }
    // Voltar: primeiro o histórico da página (ex.: sair do login), depois fecha a janela.
    BackHandler { backOrClose() }

    val avatar = remember {
        runCatching {
            context.assets.open("muse/avatar_muse.webp").use { BitmapFactory.decodeStream(it) }
        }.getOrNull()?.asImageBitmap()
    }

    Box(Modifier.fillMaxSize().background(c.bg)) {
        CircuitBackdrop()
        OnPhotoSurfaces {
            Column(Modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    JIconButton(JIcons.Back, "Voltar", ::backOrClose, size = 52.dp, iconSize = 22.dp)
                    Spacer(Modifier.width(10.dp))
                    // Avatar da Muse (husky) visível durante a conversa, sem cobrir a página.
                    Box(
                        Modifier.size(44.dp).clip(CircleShape)
                            .background(c.surface)
                            .border(2.dp, c.accent, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        avatar?.let {
                            Image(it, contentDescription = "Muse", modifier = Modifier.size(44.dp).clip(CircleShape))
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    BasicText("Muse", style = JancarType.h1.copy(color = c.fg, fontSize = 26.sp))
                    Spacer(Modifier.weight(1f))
                    BuiltinMiniButton("Abrir no navegador") { onOpenInBrowser() }
                    Spacer(Modifier.width(10.dp))
                    JIconButton(JIcons.Close, "Fechar", onBack, size = 52.dp, iconSize = 22.dp)
                }
                // Barra de carregamento fininha, no estilo do app (sem Material).
                Box(Modifier.fillMaxWidth().height(3.dp)) {
                    if (loading) {
                        Box(
                            Modifier.fillMaxHeight()
                                .fillMaxWidth((progress.coerceIn(5, 100)) / 100f)
                                .background(c.accent),
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Box(
                    Modifier.fillMaxSize()
                        .clip(RoundedCornerShape(Dimens.RadiusCard))
                        .border(1.dp, c.surfaceBorder, RoundedCornerShape(Dimens.RadiusCard)),
                ) {
                    AndroidView(factory = { webView }, modifier = Modifier.fillMaxSize())
                    if (pageError) {
                        Column(
                            Modifier.fillMaxSize().background(c.surface).padding(28.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            BasicText(
                                "Não consegui abrir a Muse aqui dentro.",
                                style = JancarType.h1.copy(color = c.fg, fontSize = 24.sp),
                            )
                            Spacer(Modifier.height(10.dp))
                            BasicText(
                                "Pode ser a internet do tablet. Tente de novo ou abra no navegador, como antes.",
                                style = JancarType.body.copy(color = c.muted),
                            )
                            Spacer(Modifier.height(22.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                BuiltinButton(
                                    "Tentar de novo",
                                    onClick = {
                                        pageError = false
                                        loading = true
                                        if (webView.url == null) webView.loadUrl(MUSE_URL) else webView.reload()
                                    },
                                    accent = true,
                                )
                                BuiltinButton("Abrir no navegador", onClick = { onOpenInBrowser() })
                            }
                        }
                    }
                }
            }
        }
    }
}
