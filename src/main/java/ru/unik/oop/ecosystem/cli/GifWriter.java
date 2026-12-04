package ru.unik.oop.ecosystem.cli;

import java.io.IOException;
import java.io.OutputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * Кодировщик анимированного GIF89a без внешних библиотек.
 *
 * <p>Кадр — массив номеров цветов палитры длиной {@code width * height}.
 * Сжатие LZW по правилам формата GIF, кадры зациклены.</p>
 */
public final class GifWriter implements AutoCloseable {

    private final OutputStream out;
    private final int width;
    private final int height;
    private final int delay;
    private final int[] palette;
    private final int colorBits;
    private int frames;

    /**
     * @param out     поток записи
     * @param width   ширина кадра
     * @param height  высота кадра
     * @param palette палитра: тройки RGB подряд
     * @param delay   задержка кадра в сотых долях секунды
     * @throws IOException при ошибке записи
     */
    public GifWriter(OutputStream out, int width, int height, int[] palette, int delay)
            throws IOException {
        if (width <= 0 || height <= 0) {
            throw new IllegalArgumentException("Размер кадра должен быть положительным");
        }
        if (palette.length < 3 || palette.length % 3 != 0) {
            throw new IllegalArgumentException("Палитра должна содержать тройки RGB");
        }
        this.out = out;
        this.width = width;
        this.height = height;
        this.palette = palette.clone();
        this.delay = Math.max(2, delay);
        int colors = Math.max(2, palette.length / 3);
        int tableSize = 2;
        while (tableSize < colors) {
            tableSize <<= 1;
        }
        this.colorBits = Integer.numberOfTrailingZeros(tableSize);
        writeHeader(tableSize);
    }

    /**
     * @return число записанных кадров
     */
    public int frames() {
        return frames;
    }

    /**
     * Записывает один кадр.
     *
     * @param pixels номера цветов палитры
     * @throws IOException при ошибке записи
     */
    public void writeFrame(byte[] pixels) throws IOException {
        if (pixels.length != width * height) {
            throw new IllegalArgumentException("Кадр должен содержать " + width * height
                    + " клеток, получено " + pixels.length);
        }
        out.write(0x21);
        out.write(0xF9);
        out.write(0x04);
        out.write(0x04);
        writeShort(delay);
        out.write(0x00);
        out.write(0x00);

        out.write(0x2C);
        writeShort(0);
        writeShort(0);
        writeShort(width);
        writeShort(height);
        out.write(0x00);

        int minCodeSize = Math.max(2, colorBits);
        out.write(minCodeSize);
        writeBlocks(compress(pixels, minCodeSize));
        out.write(0x00);
        frames++;
    }

    @Override
    public void close() throws IOException {
        out.write(0x3B);
        out.flush();
    }

    private void writeHeader(int tableSize) throws IOException {
        for (char c : "GIF89a".toCharArray()) {
            out.write(c);
        }
        writeShort(width);
        writeShort(height);
        out.write(0x80 | ((colorBits - 1) << 4) | (colorBits - 1));
        out.write(0x00);
        out.write(0x00);
        for (int i = 0; i < tableSize; i++) {
            out.write(i * 3 < palette.length ? palette[i * 3] : 0);
            out.write(i * 3 + 1 < palette.length ? palette[i * 3 + 1] : 0);
            out.write(i * 3 + 2 < palette.length ? palette[i * 3 + 2] : 0);
        }
        // Бесконечное повторение.
        out.write(0x21);
        out.write(0xFF);
        out.write(0x0B);
        for (char c : "NETSCAPE2.0".toCharArray()) {
            out.write(c);
        }
        out.write(0x03);
        out.write(0x01);
        writeShort(0);
        out.write(0x00);
    }

    private void writeBlocks(byte[] data) throws IOException {
        for (int offset = 0; offset < data.length; offset += 255) {
            int size = Math.min(255, data.length - offset);
            out.write(size);
            out.write(data, offset, size);
        }
    }

    private void writeShort(int value) throws IOException {
        out.write(value & 0xFF);
        out.write((value >> 8) & 0xFF);
    }

    /** Сжатие LZW: коды переменной длины, младшие биты вперёд. */
    private byte[] compress(byte[] pixels, int minCodeSize) {
        int clearCode = 1 << minCodeSize;
        int endCode = clearCode + 1;
        int nextCode = clearCode + 2;
        int codeSize = minCodeSize + 1;
        int maxCode = (1 << codeSize) - 1;
        Map<Integer, Integer> dictionary = new HashMap<>();

        BitBuffer bits = new BitBuffer();
        bits.write(clearCode, codeSize);
        int prefix = pixels[0] & 0xFF;
        for (int i = 1; i < pixels.length; i++) {
            int value = pixels[i] & 0xFF;
            int key = (prefix << 8) | value;
            Integer code = dictionary.get(key);
            if (code != null) {
                prefix = code;
                continue;
            }
            bits.write(prefix, codeSize);
            if (nextCode < 4096) {
                if (nextCode > maxCode && codeSize < 12) {
                    codeSize++;
                    maxCode = (1 << codeSize) - 1;
                }
                dictionary.put(key, nextCode++);
            } else {
                bits.write(clearCode, codeSize);
                dictionary.clear();
                nextCode = clearCode + 2;
                codeSize = minCodeSize + 1;
                maxCode = (1 << codeSize) - 1;
            }
            prefix = value;
        }
        bits.write(prefix, codeSize);
        bits.write(endCode, codeSize);
        return bits.toBytes();
    }

    /** Накопитель битов: записывает коды переменной длины. */
    private static final class BitBuffer {
        private final java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
        private int buffer;
        private int bitCount;

        void write(int code, int codeSize) {
            buffer |= code << bitCount;
            bitCount += codeSize;
            while (bitCount >= 8) {
                bytes.write(buffer & 0xFF);
                buffer >>>= 8;
                bitCount -= 8;
            }
        }

        byte[] toBytes() {
            if (bitCount > 0) {
                bytes.write(buffer & 0xFF);
                buffer = 0;
                bitCount = 0;
            }
            return bytes.toByteArray();
        }
    }
}
