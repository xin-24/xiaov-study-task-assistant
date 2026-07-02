package com.example.xiaovtask.service.asr;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;

final class PcmWavFile {
    static final int SAMPLE_RATE_HZ = 16_000;
    static final int CHANNEL_COUNT = 1;
    static final int BITS_PER_SAMPLE = 16;
    static final int HEADER_SIZE = 44;

    private PcmWavFile() {
    }

    static void initialize(RandomAccessFile output) throws IOException {
        output.setLength(0L);
        writeHeader(output, 0L);
    }

    static void finalizeHeader(RandomAccessFile output, long pcmByteCount) throws IOException {
        writeHeader(output, pcmByteCount);
    }

    private static void writeHeader(RandomAccessFile output, long pcmByteCount) throws IOException {
        long byteRate = SAMPLE_RATE_HZ * CHANNEL_COUNT * BITS_PER_SAMPLE / 8L;
        output.seek(0L);
        output.write("RIFF".getBytes(StandardCharsets.US_ASCII));
        writeLittleEndianInt(output, 36L + pcmByteCount);
        output.write("WAVEfmt ".getBytes(StandardCharsets.US_ASCII));
        writeLittleEndianInt(output, 16L);
        writeLittleEndianShort(output, 1);
        writeLittleEndianShort(output, CHANNEL_COUNT);
        writeLittleEndianInt(output, SAMPLE_RATE_HZ);
        writeLittleEndianInt(output, byteRate);
        writeLittleEndianShort(output, CHANNEL_COUNT * BITS_PER_SAMPLE / 8);
        writeLittleEndianShort(output, BITS_PER_SAMPLE);
        output.write("data".getBytes(StandardCharsets.US_ASCII));
        writeLittleEndianInt(output, pcmByteCount);
    }

    private static void writeLittleEndianInt(RandomAccessFile output, long value) throws IOException {
        output.write((int) (value & 0xff));
        output.write((int) ((value >> 8) & 0xff));
        output.write((int) ((value >> 16) & 0xff));
        output.write((int) ((value >> 24) & 0xff));
    }

    private static void writeLittleEndianShort(RandomAccessFile output, int value) throws IOException {
        output.write(value & 0xff);
        output.write((value >> 8) & 0xff);
    }
}
