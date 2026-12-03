package ru.unik.oop.ecosystem.cli;

import java.io.IOException;
import java.io.OutputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * Кодировщик анимированного GIF89a на стандартной библиотеке.
 *
 * <p>Класс не зависит от сторонних библиотек: изображение кодируется
 * индексированными цветами с палитрой и сжатием LZW, как требует формат.
 * Каждый кадр передаётся массивом индексов палитры длиной
 * {@code width * height}.</p>
 */
public final class GifWriter implements AutoCloseable {

    private final OutputStream out;
    private final int width;
    private final int height;
    private final int[] palette;
    private final int tableSize;
    private final int colorBits;
    private final int delayCentis;
    private int frames;

    /**
     * @param out         поток вывода
     * @param width       ширина кадра в пикселях
     * @param height      высота кадра в пикселях
     * @param palette     палитра: тройки RGB подряд
     * @param delayCentis задержка кадра в сотых долях секунды
     * @param loopCount   число повторов, {@code 0} — бесконечно
     * @throws IOException при ошибке записи
     */
    public GifWriter(OutputStream out, int width, int height, int[] palette,
                     int delayCentis, int loopCount) throws IOException {
        if (width <= 0 || height <= 0) {
            throw new IllegalArgumentException("Размер кадра должен быть положительным");
        }
        if (palette.length % 3 != 0 || palette.length < 3) {
            throw new IllegalArgumentException("Палитра должна содержать тройки RGB");
        }
        this.out = out;
        this.width = width;
        this.height = height;
        this.palette = palette.clone();
        this.delayCentis = Math.max(2, delayCentis);
        int colors = palette.length / 3;
        this.tableSize = nextPowerOfTwo(Math.max(2, colors));
        this.colorBits = Integer.numberOfTrailingZeros(tableSize);
        writeHeader(loopCount);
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
     * @param indices индексы палитры длиной {@code width * height}
     * @throws IOException при ошибке записи
     */
    public void writeFrame(byte[] indices) throws IOException {
        if (indices.length != width * height) {
            throw new IllegalArgumentException("Кадр должен содержать " + (width * height)
                    + " пикселей, получено " + indices.length);
        }
        // Графическое управление: задержка кадра.
        out.write(0x21);
        out.write(0xF9);
        out.write(0x04);
        out.write(0x04); // disposal = 1 (оставить изображение), прозрачности нет
        writeShort(delayCentis);
        out.write(0x00);
        out.write(0x00);

        // Дескриптор изображения.
        out.write(0x2C);
        writeShort(0);
        writeShort(0);
        writeShort(width);
        writeShort(height);
        out.write(0x00);

        int minCodeSize = Math.max(2, colorBits);
        out.write(minCodeSize);
        writeBlocks(compress(indices, minCodeSize));
        out.write(0x00);
        frames++;
    }

    @Override
    public void close() throws IOException {
        out.write(0x3B);
        out.flush();
    }

    private void writeHeader(int loopCount) throws IOException {
        out.write('G');
        out.write('I');
        out.write('F');
        out.write('8');
        out.write('9');
        out.write('a');
        writeShort(width);
        writeShort(height);
        out.write(0x80 | ((colorBits - 1) << 4) | (colorBits - 1));
        out.write(0x00);
        out.write(0x00);
        for (int i = 0; i < tableSize; i++) {
            int offset = i * 3;
            out.write(offset < palette.length ? palette[offset] : 0);
            out.write(offset + 1 < palette.length ? palette[offset + 1] : 0);
            out.write(offset + 2 < palette.length ? palette[offset + 2] : 0);
        }
        if (loopCount >= 0) {
            out.write(0x21);
            out.write(0xFF);
            out.write(0x0B);
            for (char c : "NETSCAPE2.0".toCharArray()) {
                out.write(c);
            }
            out.write(0x03);
            out.write(0x01);
            writeShort(loopCount);
            out.write(0x00);
        }
    }

    private void writeBlocks(byte[] data) throws IOException {
        int offset = 0;
        while (offset < data.length) {
            int size = Math.min(255, data.length - offset);
            out.write(size);
            out.write(data, offset, size);
            offset += size;
        }
    }

    private byte[] compress(byte[] pixels, int minCodeSize) {
        int clearCode = 1 << minCodeSize;
        int endCode = clearCode + 1;
        int nextCode = clearCode + 2;
        int codeSize = minCodeSize + 1;
        int maxCode = (1 << codeSize) - 1;
        Map<Integer, Integer> dictionary = new HashMap<>();

        BitWriter bits = new BitWriter();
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

    private void writeShort(int value) throws IOException {
        out.write(value & 0xFF);
        out.write((value >> 8) & 0xFF);
    }

    private static int nextPowerOfTwo(int value) {
        int result = 2;
        while (result < value) {
            result <<= 1;
        }
        return result;
    }

    /** Упаковка кодов переменной длины в байты, младшие биты вперёд. */
    private static final class BitWriter {
        private final java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
        private int buffer;
        private int bitCount;

        void write(int code, int codeSize) {
            buffer |= (code << bitCount);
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
