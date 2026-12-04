package ru.unik.oop.ecosystem.cli;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

/**
 * Проверки кодировщика GIF: структура файла и точное совпадение пикселей
 * после разбора собственным декодером LZW.
 */
class GifWriterTest {

    private static final int[] PALETTE = {
            0, 0, 0,
            255, 0, 0,
            0, 255, 0,
            0, 0, 255,
            255, 255, 0,
            255, 0, 255,
            0, 255, 255,
            255, 255, 255,
            128, 128, 128,
            64, 64, 64,
            32, 32, 32,
            96, 96, 96,
            160, 160, 160,
            200, 100, 50,
            50, 100, 200,
            10, 20, 30
    };

    @Test
    void writesHeaderFramesAndTrailer() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] frame = new byte[12];
        Arrays.fill(frame, (byte) 3);
        try (GifWriter writer = new GifWriter(out, 4, 3, PALETTE, 10)) {
            writer.writeFrame(frame);
            writer.writeFrame(frame);
            assertEquals(2, writer.frames());
        }
        byte[] gif = out.toByteArray();
        assertEquals("GIF89a", new String(gif, 0, 6, StandardCharsets.US_ASCII));
        assertEquals(4, gif[6] & 0xFF);
        assertEquals(3, gif[8] & 0xFF);
        assertEquals(0x3B, gif[gif.length - 1] & 0xFF);
        assertEquals(2, readFrames(gif).size());
    }

    @Test
    void roundTripsGradient() throws IOException {
        byte[] pixels = new byte[40 * 30];
        for (int i = 0; i < pixels.length; i++) {
            pixels[i] = (byte) ((i / 3 + i % 7) % 16);
        }
        assertArrayEquals(pixels, roundTrip(40, 30, pixels));
    }

    @Test
    void roundTripsNoiseWithDictionaryReset() throws IOException {
        byte[] pixels = new byte[120 * 120];
        Random random = new Random(7);
        for (int i = 0; i < pixels.length; i++) {
            pixels[i] = (byte) random.nextInt(16);
        }
        assertArrayEquals(pixels, roundTrip(120, 120, pixels));
    }

    @Test
    void roundTripsSingleColour() throws IOException {
        byte[] pixels = new byte[16 * 16];
        Arrays.fill(pixels, (byte) 9);
        assertArrayEquals(pixels, roundTrip(16, 16, pixels));
    }

    @Test
    void rejectsWrongFrameSize() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (GifWriter writer = new GifWriter(out, 4, 4, PALETTE, 10)) {
            assertThrows(IllegalArgumentException.class, () -> writer.writeFrame(new byte[5]));
        }
    }

    private byte[] roundTrip(int width, int height, byte[] pixels) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (GifWriter writer = new GifWriter(out, width, height, PALETTE, 10)) {
            writer.writeFrame(pixels);
        }
        List<byte[]> frames = readFrames(out.toByteArray());
        assertEquals(1, frames.size());
        return frames.get(0);
    }

    /** Разбирает GIF: находит кадры и распаковывает их LZW. */
    private List<byte[]> readFrames(byte[] gif) {
        List<byte[]> frames = new ArrayList<>();
        int position = 13;
        int packed = gif[10] & 0xFF;
        if ((packed & 0x80) != 0) {
            position += 3 * (1 << ((packed & 0x07) + 1));
        }
        while (position < gif.length) {
            int block = gif[position++] & 0xFF;
            if (block == 0x3B) {
                break;
            }
            if (block == 0x21) {
                position++;
                position = skipBlocks(gif, position);
            } else if (block == 0x2C) {
                int width = (gif[position + 4] & 0xFF) | ((gif[position + 5] & 0xFF) << 8);
                int height = (gif[position + 6] & 0xFF) | ((gif[position + 7] & 0xFF) << 8);
                int localPacked = gif[position + 8] & 0xFF;
                position += 9;
                if ((localPacked & 0x80) != 0) {
                    position += 3 * (1 << ((localPacked & 0x07) + 1));
                }
                int minCodeSize = gif[position++] & 0xFF;
                byte[] data = collectBlocks(gif, position);
                position = skipBlocks(gif, position);
                frames.add(decode(data, minCodeSize, width * height));
            } else {
                throw new IllegalStateException("Неизвестный блок GIF: " + block);
            }
        }
        return frames;
    }

    private int skipBlocks(byte[] gif, int position) {
        while (true) {
            int size = gif[position++] & 0xFF;
            if (size == 0) {
                return position;
            }
            position += size;
        }
    }

    private byte[] collectBlocks(byte[] gif, int position) {
        ByteArrayOutputStream data = new ByteArrayOutputStream();
        while (true) {
            int size = gif[position++] & 0xFF;
            if (size == 0) {
                return data.toByteArray();
            }
            data.write(gif, position, size);
            position += size;
        }
    }

    private byte[] decode(byte[] data, int minCodeSize, int expected) {
        int clear = 1 << minCodeSize;
        int end = clear + 1;
        int codeSize = minCodeSize + 1;
        List<byte[]> table = new ArrayList<>();
        resetTable(table, clear);
        int nextCode = end + 1;
        byte[] previous = null;
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int accumulator = 0;
        int bits = 0;
        int position = 0;
        while (true) {
            while (bits < codeSize) {
                if (position >= data.length) {
                    return out.toByteArray();
                }
                accumulator |= (data[position++] & 0xFF) << bits;
                bits += 8;
            }
            int code = accumulator & ((1 << codeSize) - 1);
            accumulator >>>= codeSize;
            bits -= codeSize;
            if (code == clear) {
                resetTable(table, clear);
                nextCode = end + 1;
                codeSize = minCodeSize + 1;
                previous = null;
                continue;
            }
            if (code == end) {
                return out.toByteArray();
            }
            byte[] entry;
            if (previous == null) {
                entry = table.get(code);
                out.write(entry, 0, entry.length);
                previous = entry;
                continue;
            }
            if (code < table.size() && table.get(code) != null) {
                entry = table.get(code);
            } else if (code == nextCode) {
                entry = Arrays.copyOf(previous, previous.length + 1);
                entry[previous.length] = previous[0];
            } else {
                throw new IllegalStateException("Некорректный код LZW: " + code);
            }
            out.write(entry, 0, entry.length);
            byte[] added = Arrays.copyOf(previous, previous.length + 1);
            added[previous.length] = entry[0];
            if (nextCode < 4096) {
                table.add(nextCode, added);
                nextCode++;
                if (nextCode == (1 << codeSize) && codeSize < 12) {
                    codeSize++;
                }
            }
            previous = entry;
        }
    }

    private void resetTable(List<byte[]> table, int clear) {
        table.clear();
        for (int i = 0; i < clear; i++) {
            table.add(new byte[]{(byte) i});
        }
        table.add(null);
        table.add(null);
    }
}
