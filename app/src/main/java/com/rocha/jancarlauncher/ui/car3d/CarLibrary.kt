package com.rocha.jancarlauncher.ui.car3d

/**
 * Biblioteca de carros do app (pedido da Mayra, 2026-12-09): modelos prontos embutidos no APK, cada um com foto
 * 3/4 frontal, fundo transparente, sem placa, máscara da lataria e cor padrão. O Palio é o carro da Mayra e vem
 * selecionado; os outros são os populares no Brasil.
 *
 * Outro modelo, cor ou ano: a usuária pede para a Muse na conversa (a Muse gera a imagem do carro) e importa pela
 * galeria — a criação acontece na conversa, não dentro do app offline (ver README). A foto importada vira o carro
 * "Galeria" ([CUSTOM_ID]).
 */
data class LibraryCar(
    val id: String,
    val name: String,
    val year: String,
    val defaultPaint: CarPaint,
    val photoAsset: String,
    val maskAsset: String,
)

object CarLibrary {
    const val CUSTOM_ID = "custom"
    const val DEFAULT_ID = "palio"

    val cars: List<LibraryCar> = listOf(
        LibraryCar("palio", "Fiat Palio Fire 1.0 16V", "2001", CarPaint.Original, "car/photo.png", "car/body_mask.png"),
        LibraryCar("fox", "Volkswagen Fox 1.0", "2014", CarPaint.Original, "car/fox_photo.png", "car/fox_body_mask.png"),
        LibraryCar("gol", "Volkswagen Gol G5 1.0", "2012", CarPaint.Branco, "car/gol_photo.png", "car/gol_body_mask.png"),
        LibraryCar("uno", "Fiat Uno Vivace 1.0", "2013", CarPaint.Vermelho, "car/uno_photo.png", "car/uno_body_mask.png"),
        LibraryCar("celta", "Chevrolet Celta 1.0", "2012", CarPaint.AzulClaro, "car/celta_photo.png", "car/celta_body_mask.png"),
        LibraryCar("onix", "Chevrolet Onix 1.0", "2015", CarPaint.Grafite, "car/onix_photo.png", "car/onix_body_mask.png"),
    )

    fun byId(id: String?): LibraryCar? = cars.firstOrNull { it.id == id }

    /** Carro em uso; desconhecido = Palio. */
    fun current(id: String?): LibraryCar = byId(id) ?: cars.first()
}
