package com.local.notedesk.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import android.widget.Toast

class MainActivity : ComponentActivity() {
    private val model: NotesViewModel by viewModels()
    private val export = registerForActivityResult(ActivityResultContracts.CreateDocument("text/markdown")) {
        model.finishExport(it, ::exportResult)
    }
    private val exportArchive = registerForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) {
        model.finishExport(it, ::exportResult)
    }
    private val importPage = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) model.importPage(uri, ::message)
    }

    private val choosePhoto = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) model.chooseWorkspacePhoto(uri) { message("Não foi possível usar essa foto.") }
    }

    private fun message(text: String) {
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show()
    }

    private fun exportResult(success: Boolean) {
        message(if (success) "Exportação concluída" else "Não foi possível exportar")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NoteDeskScreen(
                model = model,
                choosePhoto = { choosePhoto.launch("image/*") },
                importPage = { importPage.launch(arrayOf("*/*")) },
                export = { note ->
                    model.prepareExport(
                        note,
                        ready = { name, archive ->
                            if (archive) exportArchive.launch(name) else export.launch(name)
                        },
                        failed = { exportResult(false) },
                    )
                },
            )
        }
    }

    override fun onStop() {
        model.flush()
        super.onStop()
    }
}
