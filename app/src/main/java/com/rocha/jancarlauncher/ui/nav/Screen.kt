package com.rocha.jancarlauncher.ui.nav

/**
 * [Off] = tela apagada pelo botão "Apagar tela" (preta, brilho mínimo; ver `power/ScreenOffPolicy`).
 * [Dash] = Painel de velocidade/RPM (ver `ui/dash`).
 * [Car] = foto do carro com luzes e portas, aberta pelo Painel (ver `ui/car3d`).
 * [Obd] = tela OBD com abas (conexão, sensores, viagens, falhas), aberta pela chave inglesa da Home e pelos Ajustes.
 * [Settings] = Ajustes do launcher (tema, OBD, atualização, relatório de erros...), aberta pelo chip "Ajustes" da Home.
 * [Library] = biblioteca de carros (modelos prontos + importar da galeria), aberta pela tela do Carro e pelos Ajustes.
 * [Map] = mapa com GPS e limite da via, aberto pelo Painel.
 * [VehicleSelect] = meus veículos (multimarcas), aberto pelos Ajustes (ver `ui/catalog`).
 * [Car3d] = veículo em 3D genérico, aberto pela tela Meus veículos (ver `ui/car3d`).
 * [TechPin] = PIN do Modo Técnico, aberto pelos Ajustes.
 * [TechHome] = menu do Modo Técnico (depois do PIN), aberto pelo PIN.
 * [TechDiagnosis] = diagnóstico OBD do Modo Técnico, aberto pelo menu técnico.
 * [TechClear] = apagar erros (com confirmação), aberto pelo diagnóstico ou pelo menu técnico.
 * [TechChangePin] = alterar o PIN, aberto pelo menu técnico.
 * [TechHistory] = histórico de diagnósticos, aberto pelo menu técnico.
 * [BuiltinRadio] = rádio por internet embutida (tablet), aberta quando o app de rádio da central não está instalado.
 * [BuiltinMusic] = música local embutida (tablet), idem para o app de música da central.
 * [BuiltinVideo] = vídeo local embutido (tablet), idem para o app de vídeo da central.
 * [BuiltinGallery] = galeria de fotos embutida (tablet), idem para o app de galeria da central.
 * [BuiltinFiles] = arquivos embutido (tablet), idem para o gerenciador de arquivos da central.
 * [BuiltinEq] = equalizador embutido (tablet), idem para o EQ da central.
 * [ShortcutPicker] = escolher app de um atalho, aberto pela seção Atalhos dos Ajustes.
 * [Muse] = Muse numa janela dentro do app (WebView de muse.ai), aberta pelo atalho da Home/gaveta
 * e pelo comando de voz "falar com a Muse" (ver `ui/muse`).
 * [Spotify] = Spotify dentro do Mya Car (playlists e controles), aberto pela gaveta e pelo atalho de música
 * quando ele aponta para o Spotify (ver `ui/spotify`).
 */
enum class Screen { Welcome, Home, Drawer, Off, Dash, Car, Settings, Obd, Library, Map, VehicleSelect, Car3d, TechPin, TechHome, TechDiagnosis, TechClear, TechChangePin, TechHistory, BuiltinRadio, BuiltinMusic, BuiltinVideo, BuiltinGallery, BuiltinFiles, BuiltinEq, ShortcutPicker, Muse, Spotify }
