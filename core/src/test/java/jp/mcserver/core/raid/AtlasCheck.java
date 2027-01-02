package jp.mcserver.core.raid;

import java.io.DataInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * 道具の絵が、クライアントの1枚の大きな絵（アトラス）へ漏れなく並ぶかを確かめる。
 *
 * <p>クライアントは絵を背の高い順に置き、場所が足りなくなると全体を右か下へ広げる。
 * このとき広げた場所に絵が入ったかを確かめないため、下へ広げた場所の横幅より絵が広いと、
 * <b>何の警告も無くその絵だけが捨てられる</b>（桃色と黒の市松になる）。
 * 並びは絵の大きさの組み合わせで決まるため、1枚を直しただけで別の絵が消えることがある。
 * そこでクライアントと同じ手順をここで再現し、1枚でも消えるなら書き出しを失敗させる。
 */
final class AtlasCheck {

    /** 1枚の絵。 */
    record Sprite(String name, int width, int height) {
    }

    /** 並べた結果。 */
    record Result(int width, int height, List<String> lost) {
    }

    /** 広く使われている描画装置の上限。これより小さいものは対象にしない。 */
    static final int MAX_SIZE = 16384;

    private AtlasCheck() {
    }

    /** 道具の絵をすべて読む。大きさは見出しの部分だけで分かる。 */
    static List<Sprite> sprites(Path pack) throws IOException {
        Path root = pack.resolve("assets/minecraft/textures");
        List<Sprite> sprites = new ArrayList<>();
        try (Stream<Path> files = Files.walk(root.resolve("item"))) {
            for (Path file : files.filter(path -> path.toString().endsWith(".png")).toList()) {
                try (DataInputStream in = new DataInputStream(Files.newInputStream(file))) {
                    in.skipNBytes(16);
                    sprites.add(new Sprite(root.relativize(file).toString().replace('\\', '/')
                            .replace(".png", ""), in.readInt(), in.readInt()));
                }
            }
        }
        return sprites;
    }

    /** 余白の取り方（異方性の設定で1〜16に変わる）を変えながら、消える絵を探す。空なら問題ない。 */
    static List<String> problems(List<Sprite> sprites) {
        List<String> problems = new ArrayList<>();
        for (int padding = 1; padding <= 16; padding *= 2) {
            Result result = arrange(sprites, padding, MAX_SIZE);
            for (String lost : result.lost()) {
                problems.add(lost + "（余白" + padding + "）");
            }
        }
        return problems;
    }

    /** クライアントと同じ手順で並べる。 */
    static Result arrange(List<Sprite> sprites, int padding, int max) {
        List<Sprite> ordered = new ArrayList<>(sprites);
        ordered.sort(Comparator.comparingInt((Sprite s) -> -s.height())
                .thenComparingInt(s -> -s.width()).thenComparing(Sprite::name));
        List<Region> storage = new ArrayList<>();
        List<String> lost = new ArrayList<>();
        int width = 0;
        int height = 0;
        next:
        for (Sprite sprite : ordered) {
            int w = sprite.width() + padding * 2;
            int h = sprite.height() + padding * 2;
            for (Region region : storage) {
                if (region.add(w, h)) {
                    continue next;
                }
            }
            int wider = powerOfTwo(width + w);
            int taller = powerOfTwo(height + h);
            boolean canWiden = wider <= max;
            boolean canHeighten = taller <= max;
            if (!canWiden && !canHeighten) {
                lost.add(sprite.name());
                continue;
            }
            boolean growsRight = canWiden && powerOfTwo(width) != wider;
            boolean growsDown = canHeighten && powerOfTwo(height) != taller;
            boolean right = growsRight ^ growsDown ? growsRight
                    : canWiden && powerOfTwo(width) <= powerOfTwo(height);
            Region added;
            if (right) {
                if (height == 0) {
                    height = taller;
                }
                added = new Region(wider - width, height);
                width = wider;
            } else {
                added = new Region(width, taller - height);
                height = taller;
            }
            if (!added.add(w, h)) {
                lost.add(sprite.name());
            }
            storage.add(added);
        }
        return new Result(width, height, lost);
    }

    private static int powerOfTwo(int value) {
        return value <= 1 ? value : Integer.highestOneBit(value - 1) << 1;
    }

    /** アトラスの中の空き場所。絵を置くと残りを2つに割る。 */
    private static final class Region {
        final int width;
        final int height;
        boolean filled;
        List<Region> parts;

        Region(int width, int height) {
            this.width = width;
            this.height = height;
        }

        boolean add(int w, int h) {
            if (filled || w > width || h > height) {
                return false;
            }
            if (w == width && h == height) {
                filled = true;
                return true;
            }
            if (parts == null) {
                parts = new ArrayList<>();
                parts.add(new Region(w, h));
                int restWidth = width - w;
                int restHeight = height - h;
                if (restWidth > 0 && restHeight > 0) {
                    if (Math.max(height, restWidth) >= Math.max(width, restHeight)) {
                        parts.add(new Region(w, restHeight));
                        parts.add(new Region(restWidth, height));
                    } else {
                        parts.add(new Region(restWidth, h));
                        parts.add(new Region(width, restHeight));
                    }
                } else if (restWidth == 0) {
                    parts.add(new Region(w, restHeight));
                } else {
                    parts.add(new Region(restWidth, h));
                }
            }
            for (Region part : parts) {
                if (part.add(w, h)) {
                    return true;
                }
            }
            return false;
        }
    }
}
