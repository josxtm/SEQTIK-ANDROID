package org.mwave.seqtik.soundlab

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.DocumentsContract
import android.os.Environment
import java.io.File
import java.io.FileOutputStream
import java.nio.channels.FileLock

/** Candidate Android-only adapter, not compiled/installed. Never accept a URI from arbitrary
 * import/JSON or a display-name match. Trusted supervisor supplies admission facts after verifying
 * actual tablet identity, local volume, permissions, isolation and sync/backup policy. */
internal class LocalRoot private constructor(val context: Context, val tree: Uri) {
    companion object {
        fun picker(): Intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
            .putExtra(Intent.EXTRA_LOCAL_ONLY, true)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or
                Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        fun admit(context: Context, uri: Uri, verifiedTablet: Boolean, verifiedNoCloudSync: Boolean): LocalRoot {
            require(uri.scheme == "content" && uri.encodedQuery == null && uri.encodedFragment == null)
            require(uri.pathSegments.size == 2 && uri.pathSegments.first() == "tree" &&
                DocumentsContract.isTreeUri(uri) &&
                uri.authority == SoundContract.LOCAL_AUTHORITY &&
                DocumentsContract.getTreeDocumentId(uri) == SoundContract.TREE)
            val pi = requireNotNull(context.packageManager.resolveContentProvider(uri.authority!!, 0))
            val systemSigned = context.packageManager.checkSignatures("android", pi.packageName) ==
                PackageManager.SIGNATURE_MATCH
            val grant = context.contentResolver.persistedUriPermissions.singleOrNull { it.uri == uri }
            val local = Environment.getExternalStorageState() == Environment.MEDIA_MOUNTED &&
                !Environment.isExternalStorageRemovable() && Environment.isExternalStorageEmulated()
            SoundContract.LocalGrant(uri.authority, DocumentsContract.getTreeDocumentId(uri),
                systemSigned, grant?.isReadPermission == true, grant?.isWritePermission == true,
                verifiedTablet, verifiedNoCloudSync, local).verify()
            return LocalRoot(context, uri)
        }
    }
    // The returned URI must be checked every time, including provider return values from create/rename.
    private val base = DocumentsContract.buildDocumentUriUsingTree(tree, SoundContract.TREE)
    fun checkChild(uri: Uri): Uri {
        require(uri.scheme == "content" && uri.authority == SoundContract.LOCAL_AUTHORITY &&
            uri.encodedQuery == null && uri.encodedFragment == null)
        require(uri.pathSegments.size == 4 && uri.pathSegments[0] == "tree" && uri.pathSegments[2] == "document" &&
            DocumentsContract.getTreeDocumentId(uri) == SoundContract.TREE)
        val id = DocumentsContract.getDocumentId(uri)
        val prefix = SoundContract.TREE + "/"
        require(id.startsWith(prefix) && id.removePrefix(prefix)
            .matches(Regex("[A-Za-z0-9._-]{1,160}")) && id.removePrefix(prefix) !in setOf(".", ".."))
        return uri
    }
    fun newChild(name: String, mime: String): Uri {
        require(name.matches(Regex("[A-Za-z0-9._-]{1,160}")) && name !in setOf(".", ".."))
        // Caller chooses random attempt id, holds exclusive lease, and checks name absence.
        val made = requireNotNull(DocumentsContract.createDocument(context.contentResolver, base, mime, name))
        val checked = checkChild(made)
        require(DocumentsContract.getDocumentId(checked) == SoundContract.TREE + "/" + name)
        return checked
    }
    /** One writer across cooperating app processes. No claims against other apps with storage access. */
    fun <T> exclusive(block: (FileLock) -> T): T {
        val f = File(context.noBackupFilesDir, "sound-lab-exclusive.lock")
        return FileOutputStream(f, true).channel.use { channel ->
            val lease = requireNotNull(channel.tryLock()) { "BUSY" }
            lease.use { block(it) }
        }
    }
}
