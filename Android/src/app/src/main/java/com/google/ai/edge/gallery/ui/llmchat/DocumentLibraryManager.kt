/*
 * Copyright 2026
 * Local text-document library for LLM chat.
 */
package com.google.ai.edge.gallery.ui.llmchat

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.File
import java.util.UUID

data class LibraryDocument(
  val id: String,
  val name: String,
  val content: String,
  val addedAt: Long = System.currentTimeMillis(),
)

class DocumentLibraryManager(context: Context) {
  private val file = File(context.filesDir, "document_library.json")
  private val gson = Gson()
  private val listType = object : TypeToken<MutableList<LibraryDocument>>() {}.type

  @Synchronized
  fun getDocuments(): List<LibraryDocument> =
    runCatching {
      if (!file.exists()) emptyList()
      else (gson.fromJson<MutableList<LibraryDocument>>(file.readText(), listType) ?: mutableListOf())
    }.getOrDefault(emptyList())

  @Synchronized
  fun addDocument(name: String, content: String): LibraryDocument {
    require(content.isNotBlank()) { "Document is empty" }
    val docs = getDocuments().toMutableList()
    val doc = LibraryDocument(UUID.randomUUID().toString(), name, content)
    docs.add(doc)
    save(docs)
    return doc
  }

  @Synchronized
  fun deleteDocument(id: String) {
    save(getDocuments().filterNot { it.id == id })
  }

  /** Returns relevant local passages to prepend to a user's question. */
  fun buildContext(question: String, maxChars: Int = 10000): String {
    if (question.isBlank()) return ""
    val docs = getDocuments()
    if (docs.isEmpty()) return ""
    val terms = Regex("[\\p{L}\\p{N}]{3,}")
      .findAll(question.lowercase())
      .map { it.value }
      .distinct()
      .toList()
    val ranked = docs.mapNotNull { doc ->
      val lower = doc.content.lowercase()
      val score = terms.count { lower.contains(it) }
      if (score == 0) null else doc to score
    }.sortedByDescending { it.second }

    val selected = ranked.take(4)
    if (selected.isEmpty()) return ""
    val result = StringBuilder(
      "مقاطع من مكتبة المستندات المحلية. استخدمها للإجابة عن السؤال، واذكر اسم المستند. إذا لم تتضمن المقاطع الإجابة فصرّح بذلك ولا تخمّن.\n"
    )
    for ((doc, _) in selected) {
      if (result.length >= maxChars) break
      val remaining = maxChars - result.length
      result.append("\n[المستند: ").append(doc.name).append("]\n")
      result.append(doc.content.take(remaining.coerceAtLeast(0)))
      result.append('\n')
    }
    return result.toString().take(maxChars)
  }

  private fun save(documents: List<LibraryDocument>) {
    file.parentFile?.mkdirs()
    file.writeText(gson.toJson(documents))
  }
}
