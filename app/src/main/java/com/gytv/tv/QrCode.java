package com.gytv.tv;

/**
 * 极简 QR Code（Model 2）编码器，零第三方依赖（API 14 可用）。
 * 仅实现电视投屏输入所需的 Byte 模式 + 纠错等级 M + 版本 1~5（最多 84 字节，足够容纳局域网 URL），
 * 自动选择最小可容纳版本，固定使用掩码 0，输出模块矩阵供 QrCodeView 绘制。
 */
final class QrCode {

    /** 版本 1~5（纠错等级 M）：{数据码字数, 分块数, 每块纠错码字数} */
    private static final int[][] M_TABLE = {
            { 16, 1, 10 }, // v1: 26 总码字, 1 块 (26,16)
            { 28, 1, 16 }, // v2: 44 总码字, 1 块 (44,28)
            { 44, 1, 26 }, // v3: 70 总码字, 1 块 (70,44)
            { 64, 2, 18 }, // v4: 100 总码字, 2 块 (50,32)
            { 86, 2, 24 }  // v5: 134 总码字, 2 块 (67,43)
    };

    private static final int[] GF_EXP = new int[512];
    private static final int[] GF_LOG = new int[256];

    static {
        int x = 1;
        for (int i = 0; i < 255; i++) {
            GF_EXP[i] = x;
            GF_LOG[x] = i;
            x <<= 1;
            if ((x & 0x100) != 0) {
                x ^= 0x11D;
            }
        }
        for (int i = 255; i < 512; i++) {
            GF_EXP[i] = GF_EXP[i - 255];
        }
    }

    private QrCode() {
    }

    /** 生成二维码模块矩阵（true = 黑），不含静区；失败返回 null。 */
    static boolean[][] encode(String text) {
        if (text == null) {
            return null;
        }
        byte[] data;
        try {
            data = text.getBytes("UTF-8");
        } catch (Exception e) {
            return null;
        }
        if (data.length > 84) {
            return null;
        }
        int version = 0;
        for (int v = 0; v < M_TABLE.length; v++) {
            int capacityBits = M_TABLE[v][0] * 8;
            if (4 + 8 + data.length * 8 <= capacityBits) {
                version = v + 1;
                break;
            }
        }
        if (version == 0) {
            return null;
        }
        int totalDataCw = M_TABLE[version - 1][0];
        int numBlocks = M_TABLE[version - 1][1];
        int eccPerBlock = M_TABLE[version - 1][2];
        int dataPerBlock = totalDataCw / numBlocks;

        // 1) 按 bit 组装数据段：模式 0100 + 长度(8bit) + 字节 + 终止符 + 字节对齐 + 填充码字
        int[] bitBuf = new int[totalDataCw * 8];
        int bitLen = 0;
        bitLen = appendBits(bitBuf, bitLen, 0x4, 4);
        bitLen = appendBits(bitBuf, bitLen, data.length, 8);
        for (int i = 0; i < data.length; i++) {
            bitLen = appendBits(bitBuf, bitLen, data[i] & 0xFF, 8);
        }
        int capacityBits = totalDataCw * 8;
        int terminator = Math.min(4, capacityBits - bitLen);
        bitLen = appendBits(bitBuf, bitLen, 0, terminator);
        while (bitLen % 8 != 0) {
            bitLen = appendBits(bitBuf, bitLen, 0, 1);
        }
        int[] dataCw = new int[totalDataCw];
        int cwIndex = 0;
        for (int i = 0; i < bitLen; i += 8) {
            int b = 0;
            for (int j = 0; j < 8; j++) {
                b = (b << 1) | bitBuf[i + j];
            }
            dataCw[cwIndex++] = b;
        }
        for (int pad = 0; cwIndex < totalDataCw; pad++) {
            dataCw[cwIndex++] = (pad % 2 == 0) ? 0xEC : 0x11;
        }

        // 2) 分块计算 Reed-Solomon 纠错码并交织
        int[] gen = rsGenerator(eccPerBlock);
        int[][] eccBlocks = new int[numBlocks][eccPerBlock];
        for (int b = 0; b < numBlocks; b++) {
            int[] block = new int[dataPerBlock];
            System.arraycopy(dataCw, b * dataPerBlock, block, 0, dataPerBlock);
            eccBlocks[b] = rsRemainder(block, gen);
        }
        int[] allCw = new int[totalDataCw + numBlocks * eccPerBlock];
        int out = 0;
        for (int i = 0; i < dataPerBlock; i++) {
            for (int b = 0; b < numBlocks; b++) {
                allCw[out++] = dataCw[b * dataPerBlock + i];
            }
        }
        for (int i = 0; i < eccPerBlock; i++) {
            for (int b = 0; b < numBlocks; b++) {
                allCw[out++] = eccBlocks[b][i];
            }
        }

        // 3) 构建矩阵
        int size = 17 + version * 4;
        boolean[][] modules = new boolean[size][size];
        boolean[][] isFunction = new boolean[size][size];

        // 定位/定时/校正图形
        for (int i = 0; i < size; i++) {
            setFunction(modules, isFunction, 6, i, i % 2 == 0);
            setFunction(modules, isFunction, i, 6, i % 2 == 0);
        }
        drawFinder(modules, isFunction, 3, 3);
        drawFinder(modules, isFunction, size - 4, 3);
        drawFinder(modules, isFunction, 3, size - 4);
        if (version >= 2) {
            int[] positions = new int[] { 6, size - 7 };
            for (int i = 0; i < positions.length; i++) {
                for (int j = 0; j < positions.length; j++) {
                    if ((i == 0 && j == 0) || (i == 0 && j == positions.length - 1)
                            || (i == positions.length - 1 && j == 0)) {
                        continue;
                    }
                    drawAlignment(modules, isFunction, positions[i], positions[j]);
                }
            }
        }
        // 先在格式信息区域占位（避免数据写入），最后再写入真实格式信息
        drawFormatBits(modules, isFunction, size, 0);

        // 4) 数据按 zigzag 写入
        int bitIndex = 0;
        int totalBits = allCw.length * 8;
        for (int right = size - 1; right >= 1; right -= 2) {
            if (right == 6) {
                right = 5;
            }
            for (int vert = 0; vert < size; vert++) {
                for (int j = 0; j < 2; j++) {
                    int x = right - j;
                    boolean upward = ((right + 1) & 2) == 0;
                    int y = upward ? size - 1 - vert : vert;
                    if (!isFunction[y][x] && bitIndex < totalBits) {
                        modules[y][x] = ((allCw[bitIndex >>> 3] >>> (7 - (bitIndex & 7))) & 1) != 0;
                        bitIndex++;
                    }
                }
            }
        }

        // 5) 掩码 0：(row + col) % 2 == 0 反转
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                if (!isFunction[y][x] && ((x + y) & 1) == 0) {
                    modules[y][x] = !modules[y][x];
                }
            }
        }
        drawFormatBits(modules, isFunction, size, 0);
        return modules;
    }

    private static int appendBits(int[] buf, int len, int value, int count) {
        for (int i = count - 1; i >= 0; i--) {
            buf[len++] = (value >>> i) & 1;
        }
        return len;
    }

    private static int gfMul(int a, int b) {
        if (a == 0 || b == 0) {
            return 0;
        }
        return GF_EXP[GF_LOG[a] + GF_LOG[b]];
    }

    /** 生成多项式（最高次项在前，最高项系数为 1）。 */
    private static int[] rsGenerator(int degree) {
        int[] gen = new int[] { 1 };
        for (int i = 0; i < degree; i++) {
            int[] next = new int[gen.length + 1];
            int c = GF_EXP[i];
            for (int j = 0; j < gen.length; j++) {
                next[j] ^= gen[j];
                next[j + 1] ^= gfMul(gen[j], c);
            }
            gen = next;
        }
        return gen;
    }

    private static int[] rsRemainder(int[] data, int[] gen) {
        int eccLen = gen.length - 1;
        int[] rem = new int[data.length + eccLen];
        System.arraycopy(data, 0, rem, 0, data.length);
        for (int i = 0; i < data.length; i++) {
            int factor = rem[i];
            if (factor == 0) {
                continue;
            }
            for (int j = 0; j < gen.length; j++) {
                rem[i + j] ^= gfMul(gen[j], factor);
            }
        }
        int[] ecc = new int[eccLen];
        System.arraycopy(rem, data.length, ecc, 0, eccLen);
        return ecc;
    }

    private static void setFunction(boolean[][] modules, boolean[][] isFunction, int x, int y, boolean dark) {
        if (x < 0 || y < 0 || y >= modules.length || x >= modules.length) {
            return;
        }
        modules[y][x] = dark;
        isFunction[y][x] = true;
    }

    private static void drawFinder(boolean[][] modules, boolean[][] isFunction, int cx, int cy) {
        for (int dy = -4; dy <= 4; dy++) {
            for (int dx = -4; dx <= 4; dx++) {
                int dist = Math.max(Math.abs(dx), Math.abs(dy));
                boolean dark = dist != 2 && dist != 4;
                setFunction(modules, isFunction, cx + dx, cy + dy, dark);
            }
        }
    }

    private static void drawAlignment(boolean[][] modules, boolean[][] isFunction, int cx, int cy) {
        for (int dy = -2; dy <= 2; dy++) {
            for (int dx = -2; dx <= 2; dx++) {
                boolean dark = Math.max(Math.abs(dx), Math.abs(dy)) != 1;
                setFunction(modules, isFunction, cx + dx, cy + dy, dark);
            }
        }
    }

    private static void drawFormatBits(boolean[][] modules, boolean[][] isFunction, int size, int mask) {
        // 纠错等级 M 的格式位为 00
        int data = (0 << 3) | mask;
        int rem = data;
        for (int i = 0; i < 10; i++) {
            rem = (rem << 1) ^ ((rem >>> 9) * 0x537);
        }
        int bits = ((data << 10) | rem) ^ 0x5412;
        // 左上角第一份
        for (int i = 0; i <= 5; i++) {
            setFunction(modules, isFunction, 8, i, getBit(bits, i));
        }
        setFunction(modules, isFunction, 8, 7, getBit(bits, 6));
        setFunction(modules, isFunction, 8, 8, getBit(bits, 7));
        setFunction(modules, isFunction, 7, 8, getBit(bits, 8));
        for (int i = 9; i < 15; i++) {
            setFunction(modules, isFunction, 14 - i, 8, getBit(bits, i));
        }
        // 左下角 + 右上角第二份
        for (int i = 0; i < 8; i++) {
            setFunction(modules, isFunction, size - 1 - i, 8, getBit(bits, i));
        }
        for (int i = 8; i < 15; i++) {
            setFunction(modules, isFunction, 8, size - 15 + i, getBit(bits, i));
        }
        // 固定黑模块
        setFunction(modules, isFunction, 8, size - 8, true);
    }

    private static boolean getBit(int value, int index) {
        return ((value >>> index) & 1) != 0;
    }
}
