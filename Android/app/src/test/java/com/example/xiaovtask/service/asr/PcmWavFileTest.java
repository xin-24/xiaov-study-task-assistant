package com.example.xiaovtask.service.asr;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.io.File;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

public class PcmWavFileTest {
    @Test
    public void finalizedHeader_describes16KhzMonoPcmPayload() throws Exception {
        File outputFile = File.createTempFile("xiaov-recording", ".wav");
        byte[] pcm = new byte[32_000];
        try {
            try (RandomAccessFile output = new RandomAccessFile(outputFile, "rw")) {
                PcmWavFile.initialize(output);
                output.seek(PcmWavFile.HEADER_SIZE);
                output.write(pcm);
                PcmWavFile.finalizeHeader(output, pcm.length);
            }

            byte[] wav = Files.readAllBytes(outputFile.toPath());
            assertArrayEquals("RIFF".getBytes(StandardCharsets.US_ASCII), slice(wav, 0, 4));
            assertArrayEquals("WAVE".getBytes(StandardCharsets.US_ASCII), slice(wav, 8, 12));
            assertArrayEquals("data".getBytes(StandardCharsets.US_ASCII), slice(wav, 36, 40));
            assertEquals(36 + pcm.length, readLittleEndianInt(wav, 4));
            assertEquals(PcmWavFile.SAMPLE_RATE_HZ, readLittleEndianInt(wav, 24));
            assertEquals(PcmWavFile.CHANNEL_COUNT, readLittleEndianShort(wav, 22));
            assertEquals(PcmWavFile.BITS_PER_SAMPLE, readLittleEndianShort(wav, 34));
            assertEquals(pcm.length, readLittleEndianInt(wav, 40));
            assertEquals(PcmWavFile.HEADER_SIZE + pcm.length, wav.length);
        } finally {
            outputFile.delete();
        }
    }

    private byte[] slice(byte[] source, int start, int end) {
        byte[] result = new byte[end - start];
        System.arraycopy(source, start, result, 0, result.length);
        return result;
    }

    private int readLittleEndianInt(byte[] source, int offset) {
        return (source[offset] & 0xff)
                | ((source[offset + 1] & 0xff) << 8)
                | ((source[offset + 2] & 0xff) << 16)
                | ((source[offset + 3] & 0xff) << 24);
    }

    private int readLittleEndianShort(byte[] source, int offset) {
        return (source[offset] & 0xff) | ((source[offset + 1] & 0xff) << 8);
    }
}
