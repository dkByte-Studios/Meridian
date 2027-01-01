package com.meridian.tracker

import com.meridian.tracker.data.ActivityRecord
import com.meridian.tracker.data.DataTransfer
import com.meridian.tracker.data.RestoreResult
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class BackupRestoreTest {

    private fun activity(id: String) =
        """{"id":"$id","title":"Run","sport":"RUN","start":1000,"distance":5000.0,"moving":1500000,""" +
            """"elapsed":1500000,"gain":10.0,"splits":[],"points":[[14.5,121.0,null,1000,0],[14.6,121.1,5.0,2000,0]]}"""

    private fun zip(vararg entries: Pair<String, String>): ByteArray = ByteArrayOutputStream().also { out ->
        ZipOutputStream(out).use { zip ->
            entries.forEach { (name, text) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(text.toByteArray())
                zip.closeEntry()
            }
        }
    }.toByteArray()

    private fun backup(count: Int, vararg extra: Pair<String, String>) = zip(
        "meridian-backup.json" to """{"count":${count + extra.size}}""",
        *Array(count) { "activities/a$it.json" to activity("a$it") },
        *extra,
    )

    private fun read(bytes: ByteArray, expected: Int, have: Set<String> = emptySet()): Pair<RestoreResult, List<List<ActivityRecord>>> {
        val batches = ArrayList<List<ActivityRecord>>()
        val result = runBlocking { DataTransfer.readBackup(bytes.inputStream(), expected, have, HashMap()) { batches.add(it) } }
        return result to batches
    }

    @Test
    fun savesInSmallBatchesAndLosesNothing() {
        val (result, batches) = read(backup(60), 60)
        assertEquals(RestoreResult(added = 60, unreadable = 0), result)
        assertEquals(listOf(25, 25, 10), batches.map { it.size })
        assertEquals(60, batches.flatten().map { it.id }.toSet().size)
        assertEquals(2, batches[0][0].points.size)
    }

    @Test
    fun keepsWhatIsAlreadyOnThePhone() {
        val (result, batches) = read(backup(3), 3, have = setOf("a1"))
        assertEquals(RestoreResult(added = 2, unreadable = 0), result)
        assertEquals(listOf("a0", "a2"), batches.flatten().map { it.id })
    }

    @Test
    fun countsDamagedActivities() {
        val (result, _) = read(backup(2, "activities/bad.json" to "{oops"), 3)
        assertEquals(RestoreResult(added = 2, unreadable = 1), result)
    }

    @Test
    fun aCutOffBackupGivesBackWhatItCan() {
        val whole = backup(40)
        val (result, batches) = read(whole.copyOf(whole.size / 3), 40)
        assertTrue(result.added in 1..39)
        assertEquals(result.added, batches.sumOf { it.size })
        assertEquals(40, result.added + result.unreadable)
    }

    @Test
    fun recognisesMeridianBackups() {
        assertEquals(4, DataTransfer.backupCount(backup(4).inputStream()))
        assertNull(DataTransfer.backupCount(zip("activities.csv" to "x").inputStream()))
        assertNull(DataTransfer.backupCount("not a zip".byteInputStream()))
    }
}
