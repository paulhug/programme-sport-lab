package com.programmesport.probe

import android.content.ContentResolver
import android.net.Uri
import com.programmesport.GpxImport
import com.programmesport.RunningRoute
import com.programmesport.export.ExportResult
import java.io.File
import java.io.IOException

/**
 * Adaptateur candidat (pour Work) entre les API fichiers Android et les moteurs Outdoor : lecture bornée par
 * `ContentResolver` (aucune permission de stockage : l'URI vient du sélecteur de documents), refus et erreurs
 * d'E/S distingués, écriture d'export atomique. Ne touche ni aux permissions, ni au partage, ni à l'UI.
 */
object AndroidGpxFiles {
    sealed interface Outcome {
        data class Imported(val bytes: ByteArray, val routes: List<RunningRoute>) : Outcome
        /** Contenu refusé par les garde-fous (taille, DTD, coordonnées…) : message sûr à afficher. */
        data class Refused(val reasonFr: String) : Outcome
        /** Fichier illisible (supprimé, révoqué, flux interrompu). */
        data class IoFailure(val reasonFr: String) : Outcome
    }

    fun read(resolver: ContentResolver, uri: Uri, importedAtMillis: Long, maxBytes: Int = GpxImport.MAX_BYTES): Outcome {
        val stream = try { resolver.openInputStream(uri) } catch (e: IOException) { null } catch (e: SecurityException) { return Outcome.IoFailure("Accès au fichier révoqué") }
        return read(stream ?: return Outcome.IoFailure("Fichier indisponible"), importedAtMillis, maxBytes)
    }

    /** Variante flux (fournisseur de documents distant, flux interrompu) : le flux est toujours fermé. */
    fun read(stream: java.io.InputStream, importedAtMillis: Long, maxBytes: Int = GpxImport.MAX_BYTES): Outcome {
        val bytes = try {
            stream.use { input ->
                val buf = java.io.ByteArrayOutputStream()
                val chunk = ByteArray(64 * 1024)
                while (true) {
                    val n = input.read(chunk)
                    if (n < 0) break
                    buf.write(chunk, 0, n)
                    // Lecture interrompue au-delà du plafond : jamais de chargement intégral d'un fichier géant.
                    if (buf.size() > maxBytes) return Outcome.Refused("GPX trop volumineux : maximum ${maxBytes / 1_000_000} Mo")
                }
                buf.toByteArray()
            }
        } catch (e: IOException) {
            return Outcome.IoFailure("Lecture du fichier impossible")
        } catch (e: SecurityException) {
            return Outcome.IoFailure("Accès au fichier révoqué")
        }
        return try {
            Outcome.Imported(bytes, GpxImport.parse(bytes, importedAtMillis))
        } catch (e: IllegalArgumentException) {
            Outcome.Refused(e.message ?: "GPX refusé")
        } catch (e: CharacterCodingException) {
            Outcome.Refused("GPX refusé : encodage non UTF-8")
        }
    }

    /** Écriture atomique (fichier temporaire puis renommage) : jamais de fichier d'export à moitié écrit. */
    fun write(dir: File, export: ExportResult): File {
        require(dir.isDirectory)
        val target = File(dir, export.fileName)
        val tmp = File(dir, export.fileName + ".part")
        tmp.outputStream().use { it.write(export.bytes); it.fd.sync() }
        if (!tmp.renameTo(target)) { tmp.delete(); throw IOException("Renommage impossible") }
        return target
    }
}
