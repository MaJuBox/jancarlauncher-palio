package com.rocha.jancarlauncher.ui.builtin

import androidx.compose.ui.unit.dp

import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

/** Um arquivo ou pasta dentro da pasta escolhida. */
data class DocumentEntry(val uri: Uri, val name: String, val isDir: Boolean, val mime: String?)

/** Filhos de uma pasta SAF, pastas primeiro e depois por nome. Erro = lista vazia, nunca crash. */
fun listDocuments(cr: ContentResolver, dirUri: Uri): List<DocumentEntry> = runCatching {
    val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(
        dirUri,
        DocumentsContract.getTreeDocumentId(dirUri),
    )
    val projection = arrayOf(
        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
        DocumentsContract.Document.COLUMN_MIME_TYPE,
    )
    buildList {
        cr.query(childrenUri, projection, null, null, null)?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
            while (cursor.moveToNext()) {
                val id = cursor.getString(idCol)
                val name = cursor.getString(nameCol)?.takeIf { it.isNotBlank() } ?: "Sem nome"
                val mime = cursor.getString(mimeCol)
                add(
                    DocumentEntry(
                        uri = DocumentsContract.buildDocumentUriUsingTree(dirUri, id),
                        name = name,
                        isDir = mime == DocumentsContract.Document.MIME_TYPE_DIR,
                        mime = mime,
                    ),
                )
            }
        }
    }.sortedWith(compareBy({ !it.isDir }, { it.name.lowercase() }))
}.getOrDefault(emptyList())

/**
 * Arquivos: navegador simples de pastas/arquivos (SAF — a usuária escolhe a pasta uma vez; o app não pede
 * acesso a tudo). Arquivo abre com o visualizador do sistema. False = nenhum app sabe abrir.
 */
@Composable
fun FilesRoute(onBack: () -> Unit) {
    val context = LocalContext.current
    var rootUri by remember { mutableStateOf<Uri?>(null) }
    var currentDir by remember { mutableStateOf<Uri?>(null) }
    var stack by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var entries by remember { mutableStateOf<List<DocumentEntry>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }

    fun load(dir: Uri) {
        currentDir = dir
        entries = listDocuments(context.contentResolver, dir)
        error = null
    }

    val pickTree = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
        rootUri = uri
        stack = emptyList()
        load(uri)
    }

    fun goBack() {
        val parent = stack.lastOrNull()
        if (parent == null) {
            onBack()
        } else {
            stack = stack.dropLast(1)
            load(parent)
        }
    }

    fun openFile(entry: DocumentEntry) {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(entry.uri, entry.mime ?: "*/*")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val ok = runCatching {
            context.startActivity(Intent.createChooser(intent, "Abrir com"))
        }.isSuccess
        error = if (ok) null else "Nenhum app no aparelho sabe abrir esse arquivo."
    }

    BuiltinScreen("ARQUIVOS", ::goBack) {
        BuiltinCard {
            BuiltinCaption("PASTA")
            if (rootUri == null) {
                BuiltinBody("Escolha uma pasta para navegar (o app só vê a pasta que você escolher).")
                BuiltinButton("Escolher pasta", onClick = { pickTree.launch(null) }, accent = true)
            } else {
                BuiltinBody(currentDir?.lastPathSegment ?: "Pasta", strong = true)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BuiltinButton("Trocar de pasta", onClick = { pickTree.launch(null) })
                    if (stack.isNotEmpty()) BuiltinButton("Voltar uma pasta", onClick = ::goBack)
                }
            }
        }
        if (rootUri != null) {
            BuiltinCard {
                BuiltinCaption("ITENS (${entries.size})")
                error?.let { BuiltinBody(it, strong = true) }
                if (entries.isEmpty()) {
                    BuiltinBody("Pasta vazia.")
                }
                entries.forEach { entry ->
                    BuiltinRow(
                        title = entry.name,
                        subtitle = if (entry.isDir) "Pasta" else (entry.mime ?: "Arquivo"),
                        onClick = {
                            if (entry.isDir) {
                                stack = stack + (currentDir ?: return@BuiltinRow)
                                load(entry.uri)
                            } else {
                                openFile(entry)
                            }
                        },
                    )
                }
            }
        }
    }
}
