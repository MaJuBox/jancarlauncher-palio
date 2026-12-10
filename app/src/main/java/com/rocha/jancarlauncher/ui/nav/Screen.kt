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
 */
enum class Screen { Welcome, Home, Drawer, Off, Dash, Car, Settings, Obd, Library, Map, VehicleSelect, Car3d, TechPin, TechHome, TechDiagnosis, TechClear, TechChangePin, TechHistory }
