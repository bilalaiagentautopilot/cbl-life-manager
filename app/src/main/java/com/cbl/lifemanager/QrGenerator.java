package com.cbl.lifemanager;

import android.graphics.Bitmap;
import android.graphics.Color;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 * Ultra-compact, 100% pure-Java QR Code generator.
 * Zero external libraries, zero APK overhead (~15KB bytecode), runs fully offline on Android.
 * Implements ISO/IEC 18004 QR Code Byte Mode with Reed-Solomon Error Correction.
 */
public final class QrGenerator {

    private QrGenerator() {}

    /**
     * Generates an Android Bitmap for the given text/URL.
     *
     * @param content URL or text to encode
     * @param sizePx  Target width/height of the generated Bitmap in pixels
     * @return Bitmap with crisp QR modules, or null if content is empty
     */
    public static Bitmap encode(String content, int sizePx) {
        if (content == null || content.trim().isEmpty()) {
            return null;
        }
        try {
            boolean[][] modules = generateQrMatrix(content.trim());
            int matrixSize = modules.length;
            int scale = Math.max(1, sizePx / matrixSize);
            int finalDim = matrixSize * scale;

            Bitmap bitmap = Bitmap.createBitmap(finalDim, finalDim, Bitmap.Config.ARGB_8888);
            int[] pixels = new int[finalDim * finalDim];

            for (int y = 0; y < finalDim; y++) {
                int my = y / scale;
                for (int x = 0; x < finalDim; x++) {
                    int mx = x / scale;
                    boolean dark = (mx < matrixSize && my < matrixSize) && modules[my][mx];
                    pixels[y * finalDim + x] = dark ? Color.BLACK : Color.WHITE;
                }
            }
            bitmap.setPixels(pixels, 0, finalDim, 0, 0, finalDim, finalDim);
            return bitmap;
        } catch (Exception e) {
            Warn.log("QrGenerator.encode", e);
            return null;
        }
    }

    /* =========================================================================
     * CORE QR CODE ENCODING (Versions 1-4 Byte Mode, Reed-Solomon Error Corr)
     * ========================================================================= */

    private static final int[] TOTAL_CODEWORDS = {0, 26, 44, 70, 100, 134, 172, 196, 242, 292, 346};
    private static final int[] DATA_CODEWORDS =  {0, 19, 34, 55, 80,  108, 136, 156, 194, 232, 274};
    private static final int[] ECC_CODEWORDS =   {0, 7,  10, 15, 20,  26,  36,  40,  48,  60,  72};

    private static boolean[][] generateQrMatrix(String text) {
        byte[] data = text.getBytes(StandardCharsets.UTF_8);

        // Pick version 1..10
        int version = 1;
        while (version <= 10 && data.length > DATA_CODEWORDS[version] - 3) {
            version++;
        }
        if (version > 10) version = 10;

        int totalData = DATA_CODEWORDS[version];
        int totalEc = ECC_CODEWORDS[version];
        int totalBytes = TOTAL_CODEWORDS[version];

        // 1. Bitstream encoding: 4 bits mode (0100 = Byte mode) + 8/16 bits length + data
        BitBuffer bits = new BitBuffer();
        bits.append(0b0100, 4); // Byte mode
        bits.append(data.length, version <= 9 ? 8 : 16);
        for (byte b : data) {
            bits.append(b & 0xFF, 8);
        }
        // Terminator
        bits.append(0, Math.min(4, totalData * 8 - bits.length()));
        // Pad to byte boundary
        while (bits.length() % 8 != 0) {
            bits.append(0, 1);
        }
        // Pad bytes 0xEC, 0x11
        int pad = 0xEC;
        while (bits.length() < totalData * 8) {
            bits.append(pad, 8);
            pad = (pad == 0xEC) ? 0x11 : 0xEC;
        }

        byte[] dataCodewords = bits.toByteArray(totalData);
        byte[] ecCodewords = calculateReedSolomon(dataCodewords, totalEc);

        byte[] allCodewords = new byte[totalBytes];
        System.arraycopy(dataCodewords, 0, allCodewords, 0, dataCodewords.length);
        System.arraycopy(ecCodewords, 0, allCodewords, dataCodewords.length, ecCodewords.length);

        // 2. Build Matrix
        int dimension = 17 + 4 * version;
        boolean[][] matrix = new boolean[dimension][dimension];
        boolean[][] isReserved = new boolean[dimension][dimension];

        // Finder patterns
        placeFinderPattern(matrix, isReserved, 0, 0);
        placeFinderPattern(matrix, isReserved, dimension - 7, 0);
        placeFinderPattern(matrix, isReserved, 0, dimension - 7);

        // Timing patterns
        for (int i = 8; i < dimension - 8; i++) {
            boolean dark = (i % 2 == 0);
            matrix[6][i] = dark; isReserved[6][i] = true;
            matrix[i][6] = dark; isReserved[i][6] = true;
        }

        // Dark module
        matrix[4 * version + 9][8] = true;
        isReserved[4 * version + 9][8] = true;

        // Alignment pattern for versions >= 2
        if (version >= 2) {
            int alignPos = dimension - 7;
            placeAlignmentPattern(matrix, isReserved, alignPos, alignPos);
        }

        // Reserve format info space
        for (int i = 0; i < 9; i++) {
            isReserved[8][i] = true;
            isReserved[i][8] = true;
            if (dimension - 1 - i >= 0) {
                isReserved[8][dimension - 1 - i] = true;
                isReserved[dimension - 1 - i][8] = true;
            }
        }

        // 3. Place data bits (Mask 0: (x + y) % 2 == 0)
        int byteIdx = 0;
        int bitIdx = 7;
        boolean upward = true;

        for (int right = dimension - 1; right > 0; right -= 2) {
            if (right == 6) right--; // Skip vertical timing column
            for (int vert = 0; vert < dimension; vert++) {
                int y = upward ? (dimension - 1 - vert) : vert;
                for (int col = 0; col < 2; col++) {
                    int x = right - col;
                    if (isReserved[y][x]) continue;

                    boolean bit = false;
                    if (byteIdx < allCodewords.length) {
                        bit = ((allCodewords[byteIdx] >>> bitIdx) & 1) != 0;
                        bitIdx--;
                        if (bitIdx < 0) {
                            bitIdx = 7;
                            byteIdx++;
                        }
                    }
                    // Apply Mask 0: flip if (x + y) % 2 == 0
                    if ((x + y) % 2 == 0) {
                        bit = !bit;
                    }
                    matrix[y][x] = bit;
                }
            }
            upward = !upward;
        }

        // 4. Place Format Info (Mask 0, Error Correction L = 01)
        int formatBits = 0b111011111000100; // Pre-calculated BCH for EC=L, Mask=0
        for (int i = 0; i < 15; i++) {
            boolean bit = ((formatBits >>> (14 - i)) & 1) != 0;
            // Top-left format info
            if (i <= 5) matrix[8][i] = bit;
            else if (i == 6) matrix[8][7] = bit;
            else if (i == 7) matrix[8][8] = bit;
            else if (i == 8) matrix[7][8] = bit;
            else matrix[14 - i][8] = bit;

            // Split around corners
            if (i < 8) matrix[dimension - 1 - i][8] = bit;
            else matrix[8][dimension - 15 + i] = bit;
        }

        // 5. Add Quiet Zone (4 modules padding)
        int quietZone = 4;
        int totalSize = dimension + quietZone * 2;
        boolean[][] finalMatrix = new boolean[totalSize][totalSize];
        for (int y = 0; y < dimension; y++) {
            for (int x = 0; x < dimension; x++) {
                finalMatrix[y + quietZone][x + quietZone] = matrix[y][x];
            }
        }
        return finalMatrix;
    }

    private static void placeFinderPattern(boolean[][] matrix, boolean[][] isReserved, int startX, int startY) {
        for (int y = -1; y <= 7; y++) {
            for (int x = -1; x <= 7; x++) {
                int px = startX + x;
                int py = startY + y;
                if (px >= 0 && px < matrix.length && py >= 0 && py < matrix.length) {
                    isReserved[py][px] = true;
                    if (x >= 0 && x <= 6 && y >= 0 && y <= 6) {
                        boolean dark = (x == 0 || x == 6 || y == 0 || y == 6 || (x >= 2 && x <= 4 && y >= 2 && y <= 4));
                        matrix[py][px] = dark;
                    }
                }
            }
        }
    }

    private static void placeAlignmentPattern(boolean[][] matrix, boolean[][] isReserved, int centerX, int centerY) {
        for (int y = -2; y <= 2; y++) {
            for (int x = -2; x <= 2; x++) {
                int px = centerX + x;
                int py = centerY + y;
                if (px >= 0 && px < matrix.length && py >= 0 && py < matrix.length) {
                    isReserved[py][px] = true;
                    boolean dark = (Math.abs(x) == 2 || Math.abs(y) == 2 || (x == 0 && y == 0));
                    matrix[py][px] = dark;
                }
            }
        }
    }

    private static byte[] calculateReedSolomon(byte[] data, int ecCount) {
        int[] generator = rsGeneratorPoly(ecCount);
        int[] msg = new int[data.length + ecCount];
        for (int i = 0; i < data.length; i++) {
            msg[i] = data[i] & 0xFF;
        }

        for (int i = 0; i < data.length; i++) {
            int factor = msg[i];
            if (factor != 0) {
                for (int j = 0; j < generator.length; j++) {
                    msg[i + j] ^= gfMultiply(generator[j], factor);
                }
            }
        }

        byte[] ec = new byte[ecCount];
        for (int i = 0; i < ecCount; i++) {
            ec[i] = (byte) msg[data.length + i];
        }
        return ec;
    }

    private static int[] rsGeneratorPoly(int degree) {
        int[] poly = {1};
        for (int i = 0; i < degree; i++) {
            int root = gfExp[i];
            int[] temp = new int[poly.length + 1];
            for (int j = 0; j < poly.length; j++) {
                temp[j] ^= gfMultiply(poly[j], root);
                temp[j + 1] ^= poly[j];
            }
            poly = temp;
        }
        return poly;
    }

    private static final int[] gfExp = new int[512];
    private static final int[] gfLog = new int[256];

    static {
        int x = 1;
        for (int i = 0; i < 255; i++) {
            gfExp[i] = x;
            gfLog[x] = i;
            x <<= 1;
            if ((x & 0x100) != 0) {
                x ^= 0x11D; // GF(2^8) irreducible polynomial
            }
        }
        for (int i = 255; i < 512; i++) {
            gfExp[i] = gfExp[i - 255];
        }
    }

    private static int gfMultiply(int a, int b) {
        if (a == 0 || b == 0) return 0;
        return gfExp[gfLog[a] + gfLog[b]];
    }

    private static final class BitBuffer {
        private final byte[] buffer = new byte[512];
        private int bitCount = 0;

        void append(int value, int bits) {
            for (int i = bits - 1; i >= 0; i--) {
                int bit = (value >>> i) & 1;
                if (bit == 1) {
                    buffer[bitCount / 8] |= (1 << (7 - (bitCount % 8)));
                }
                bitCount++;
            }
        }

        int length() { return bitCount; }

        byte[] toByteArray(int targetLength) {
            return Arrays.copyOf(buffer, targetLength);
        }
    }
}
