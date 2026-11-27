
package com.google.ai.edge.gallery.ui.llmchat

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/**
 * Manages a local document library.
 * Documents are stored on the device and remain available
 * after closing and reopening the application.
 */
object DocumentLibraryManager {

    private const val FILE_NAME = "document_library.json"

    data class Document(
        val id: String,
        val title: String,
        val content: String
    )

    private fun libraryFile(context: Context): File {
        return File(context.filesDir, FILE_NAME)
    }

    private fun loadAll(context: Context): MutableList<Document> {
        val file = libraryFile(context)

        if (!file.exists()) return mutableListOf()

        return try {
            val array = JSONArray(file.readText())
            val documents = mutableListOf<Document>()

            for (i in 0 until array.length()) {
                val item = array.getJSONObject(i)

                documents.add(
                    Document(
                        id = item.getString("id"),
                        title = item.getString("title"),
                        content = item.getString("content")
                    )
                )
            }

            documents
        } catch (e: Exception) {
            mutableListOf()
        }
    }

    private fun saveAll(
        context: Context,
        documents: List<Document>
    ) {
        val array = JSONArray()

        documents.forEach { document ->
            val item = JSONObject().apply {
                put("id", document.id)
                put("title", document.title)
                put("content", document.content)
            }

            array.put(item)
        }

        libraryFile(context).writeText(array.toString())
    }

    fun addDocument(
        context: Context,
        title: String,
        content: String
    ): Boolean {
        if (title.isBlank() || content.isBlank()) {
            return false
        }

        return try {
            val documents = loadAll(context)

            documents.add(
                Document(
                    id = UUID.randomUUID().toString(),
                    title = title,
                    content = content
                )
            )

            saveAll(context, documents)
            true
        } catch (e: Exception) {
            false
        }
    }

    fun getDocuments(context: Context): List<Document> {
        return loadAll(context)
    }

    fun deleteDocument(
        context: Context,
        documentId: String
    ): Boolean {
        return try {
            val documents = loadAll(context)
            val removed = documents.removeAll {
                it.id == documentId
            }

            if (removed) {
                saveAll(context, documents)
            }

            removed
        } catch (e: Exception) {
            false
        }
    }

    fun search(
        context: Context,
        query: String
    ): List<Document> {
        if (query.isBlank()) return emptyList()

        val words = query.trim()
            .lowercase()
            .split(Regex("\\s+"))
            .filter { it.length > 1 }

        if (words.isEmpty()) return emptyList()

        return loadAll(context).mapNotNull { document ->
            val searchableText =
                (document.title + " " + document.content)
                    .lowercase()

            val matches = words.count {
                searchableText.contains(it)
            }

            if (matches > 0) document else null
        }.sortedByDescending { document ->
            words.count {
                (document.title + " " + document.content)
                    .lowercase()
                    .contains(it)
            }
        }
    }
}
