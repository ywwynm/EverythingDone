import java.io.BufferedOutputStream;
import java.io.DataOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;

/**
 * 2026-10-25 调研：在普通 JVM 中复现 App 的背景抽样，不依赖 Android 或用户数据。
 * 参数：输出目录、样本数、种子、none/rolling；rolling 用最近四个结果模拟插入邻居。
 * 每条记录为大端序：渐变标志 1 字节，起点 ARGB 4 字节，终点 ARGB 4 字节。
 */
public class RandomBackgroundDistribution {
    private final Random random;
    private long endpointRetries;
    private long backgroundRetries;

    private RandomBackgroundDistribution(long seed) {
        random = new Random(seed);
    }

    private record Background(boolean gradient, int start, int end) {
        int representative() {
            if (!gradient) return start;
            int r = (((start >>> 16) & 255) + ((end >>> 16) & 255)) / 2;
            int g = (((start >>> 8) & 255) + ((end >>> 8) & 255)) / 2;
            int b = ((start & 255) + (end & 255)) / 2;
            return 0xff000000 | (r << 16) | (g << 8) | b;
        }
    }

    private int randomColor() {
        return 0xff000000 | (random.nextInt(256) << 16)
                | (random.nextInt(256) << 8) | random.nextInt(256);
    }

    private static boolean tooClose(int a, int b) {
        if (a == 0 || b == 0) return false;
        int dr = ((a >>> 16) & 255) - ((b >>> 16) & 255);
        int dg = ((a >>> 8) & 255) - ((b >>> 8) & 255);
        int db = (a & 255) - (b & 255);
        return Math.abs(dr) + Math.abs(dg) + Math.abs(db) < 60;
    }

    private static boolean nearAny(int value, int[] neighbors, int previous) {
        if (tooClose(value, previous)) return true;
        for (int neighbor : neighbors) if (tooClose(value, neighbor)) return true;
        return false;
    }

    private Background roll() {
        if (random.nextBoolean()) {
            int color = randomColor();
            return new Background(false, color, color);
        }
        int start = randomColor();
        int end = randomColor();
        int retries = 0;
        while (retries < 4 && tooClose(start, end)) {
            end = randomColor();
            retries++;
            endpointRetries++;
        }
        random.nextInt(8); // 保留生产代码抽取渐变方向时对随机序列的消耗。
        return new Background(true, start, end);
    }

    public static void main(String[] args) throws Exception {
        Path output = Path.of(args[0]);
        int count = Integer.parseInt(args[1]);
        long seed = Long.parseLong(args[2]);
        String scenario = args[3];
        if (count < 1 || !(scenario.equals("none") || scenario.equals("rolling"))) {
            throw new IllegalArgumentException("样本数须为正数，场景须为 none 或 rolling");
        }
        Files.createDirectories(output);
        RandomBackgroundDistribution sampler = new RandomBackgroundDistribution(seed);
        int[] neighbors = new int[4];
        int previous = 0;
        String stem = scenario + "-" + seed;
        try (DataOutputStream stream = new DataOutputStream(new BufferedOutputStream(
                Files.newOutputStream(output.resolve(stem + ".bin"))))) {
            for (int i = 0; i < count; i++) {
                Background background = sampler.roll();
                if (scenario.equals("rolling")) {
                    int spins = 0;
                    while (nearAny(background.representative(), neighbors, previous) && spins++ < 32) {
                        background = sampler.roll();
                        sampler.backgroundRetries++;
                    }
                }
                stream.writeBoolean(background.gradient);
                stream.writeInt(background.start);
                stream.writeInt(background.end);
                previous = background.representative();
                neighbors[i % neighbors.length] = previous;
            }
        }
        String metadata = "{\"count\":" + count + ",\"seed\":" + seed
                + ",\"scenario\":\"" + scenario + "\",\"endpoint_retries\":" + sampler.endpointRetries
                + ",\"background_retries\":" + sampler.backgroundRetries + "}";
        Files.writeString(output.resolve(stem + ".json"), metadata);
        System.out.println(metadata);
    }
}
