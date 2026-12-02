package com.pocketpal.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadPolicyTest {

    @Test
    fun `network failures retry until the attempt budget is exhausted`() {
        assertTrue(DownloadPolicy.shouldRetry(DownloadFailureKind.NETWORK, 0))
        assertTrue(
            DownloadPolicy.shouldRetry(
                DownloadFailureKind.NETWORK,
                DownloadPolicy.MAX_ATTEMPTS - 2,
            ),
        )
        assertFalse(
            DownloadPolicy.shouldRetry(
                DownloadFailureKind.NETWORK,
                DownloadPolicy.MAX_ATTEMPTS - 1,
            ),
        )
    }

    @Test
    fun `non retryable failures never retry`() {
        assertFalse(DownloadPolicy.shouldRetry(DownloadFailureKind.CANCELLED, 0))
        assertFalse(DownloadPolicy.shouldRetry(DownloadFailureKind.OTHER, 0))
        assertFalse(
            DownloadPolicy.shouldRetry(
                DownloadFailureKind.OTHER,
                DownloadPolicy.MAX_ATTEMPTS - 1,
            ),
        )
    }

    @Test
    fun `retryable server and integrity failures are bounded too`() {
        assertTrue(DownloadPolicy.shouldRetry(DownloadFailureKind.SERVER, 0))
        assertTrue(DownloadPolicy.shouldRetry(DownloadFailureKind.RANGE_INVALID, 0))
        assertTrue(DownloadPolicy.shouldRetry(DownloadFailureKind.SIZE_MISMATCH, 0))
        assertFalse(
            DownloadPolicy.shouldRetry(
                DownloadFailureKind.SERVER,
                DownloadPolicy.MAX_ATTEMPTS - 1,
            ),
        )
    }

    @Test
    fun `fresh and resumed responses choose the right file mode`() {
        assertEquals(
            StartAction.START_FRESH,
            DownloadPolicy.decideStart(
                existingBytes = 0,
                expectedBytes = 100,
                responseCode = 200,
            ),
        )
        assertEquals(
            StartAction.RESTART,
            DownloadPolicy.decideStart(
                existingBytes = 30,
                expectedBytes = 100,
                responseCode = 200,
            ),
        )
        assertEquals(
            StartAction.APPEND,
            DownloadPolicy.decideStart(
                existingBytes = 30,
                expectedBytes = 100,
                responseCode = 206,
            ),
        )
        assertEquals(
            StartAction.RESTART,
            DownloadPolicy.decideStart(
                existingBytes = 30,
                expectedBytes = 100,
                responseCode = 416,
            ),
        )
        assertEquals(
            StartAction.RESTART,
            DownloadPolicy.decideStart(
                existingBytes = 0,
                expectedBytes = 100,
                responseCode = 206,
            ),
        )
        assertEquals(
            StartAction.RESTART,
            DownloadPolicy.decideStart(
                existingBytes = 120,
                expectedBytes = 100,
                responseCode = 206,
            ),
        )
    }

    @Test
    fun `completed download must match expected size when known`() {
        assertTrue(DownloadPolicy.isComplete(100, 100))
        assertFalse(DownloadPolicy.isComplete(99, 100))
        assertFalse(DownloadPolicy.isComplete(101, 100))
        assertTrue(DownloadPolicy.isComplete(123, 0))
    }

    @Test
    fun `file system errors are not retryable network failures`() {
        assertEquals(
            DownloadFailureKind.NETWORK,
            DownloadPolicy.classifyException(java.io.IOException("stream was reset: CANCEL")),
        )
        assertEquals(
            DownloadFailureKind.OTHER,
            DownloadPolicy.classifyException(java.io.FileNotFoundException("missing output")),
        )
        assertEquals(
            DownloadFailureKind.OTHER,
            DownloadPolicy.classifyException(SecurityException("no write access")),
        )
    }

    @Test
    fun `content range parsing validates resume alignment`() {
        assertEquals(100L, DownloadPolicy.parseContentRangeStart("bytes 100-199/200"))
        assertEquals(0L, DownloadPolicy.parseContentRangeStart("bytes 0-0/4194304"))
        assertEquals(null, DownloadPolicy.parseContentRangeStart(null))
        assertEquals(null, DownloadPolicy.parseContentRangeStart("garbage"))

        assertEquals(200L, DownloadPolicy.parseContentRangeTotal("bytes 100-199/200"))
        assertEquals(null, DownloadPolicy.parseContentRangeTotal("bytes 100-199/*"))
        assertEquals(null, DownloadPolicy.parseContentRangeTotal(null))
    }

    @Test
    fun `http status classification drives retry policy`() {
        assertEquals(
            DownloadFailureKind.SERVER,
            DownloadPolicy.classifyHttpStatus(503),
        )
        assertEquals(
            DownloadFailureKind.RANGE_INVALID,
            DownloadPolicy.classifyHttpStatus(416),
        )
        assertEquals(
            DownloadFailureKind.OTHER,
            DownloadPolicy.classifyHttpStatus(404),
        )
        assertEquals(
            DownloadFailureKind.OTHER,
            DownloadPolicy.classifyHttpStatus(401),
        )
    }
}