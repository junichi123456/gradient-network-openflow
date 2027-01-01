package jp.mcserver.plugin.arena;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import java.util.function.Supplier;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;

/** 画面の中の一覧。上下で選び、左右で変え、決定で進む。 */
final class Menu {

    static final TextColor GOLD = TextColor.color(0xffc870);
    static final TextColor DIM = TextColor.color(0x8f98ad);

    /**
     * 1行。
     *
     * @param value 右側に出す今の値。無ければ null
     * @param side  左右で変えるとき。無ければ null
     * @param ok    決定したとき。無ければ null（左右で変えるだけの行）
     */
    private record Row(String label, Supplier<String> value, IntConsumer side, Runnable ok,
                       BooleanSupplier enabled) {
    }

    private final String title;
    private final List<String> notes = new ArrayList<>();
    private final List<Row> rows = new ArrayList<>();
    private Runnable back;
    private Supplier<String> footer = () -> null;
    private int cursor;
    private boolean aside;

    Menu(String title) {
        this.title = title;
    }

    String title() {
        return title;
    }

    Menu note(String text) {
        notes.add(text);
        return this;
    }

    Menu footer(Supplier<String> text) {
        footer = text;
        return this;
    }

    Menu go(String label, Runnable ok) {
        return go(label, null, ok, () -> true);
    }

    Menu go(String label, Supplier<String> value, Runnable ok, BooleanSupplier enabled) {
        rows.add(new Row(label, value, null, ok, enabled));
        return this;
    }

    Menu pick(String label, Supplier<String> value, IntConsumer side) {
        rows.add(new Row(label, value, side, () -> side.accept(1), () -> true));
        return this;
    }

    /** 画面の右へ寄せて出す。 */
    Menu aside() {
        aside = true;
        return this;
    }

    boolean isAside() {
        return aside;
    }

    /** 戻る先。無いときは戻れない。 */
    Menu back(Runnable back) {
        this.back = back;
        return this;
    }

    Menu at(int cursor) {
        this.cursor = Math.clamp(cursor, 0, rows.size() - 1);
        return this;
    }

    int cursor() {
        return cursor;
    }

    void move(int by) {
        cursor = Math.floorMod(cursor + by, rows.size());
    }

    /** @return 変えられたか */
    boolean side(int by) {
        Row row = rows.get(cursor);
        if (row.side() == null) {
            return false;
        }
        row.side().accept(by);
        return true;
    }

    /** @return 進めたか */
    boolean ok() {
        Row row = rows.get(cursor);
        if (!row.enabled().getAsBoolean()) {
            return false;
        }
        row.ok().run();
        return true;
    }

    boolean goBack() {
        if (back == null) {
            return false;
        }
        back.run();
        return true;
    }

    int lines() {
        return 2 + notes.size() + (notes.isEmpty() ? 0 : 1) + rows.size()
                + (footer.get() == null ? 0 : 2);
    }

    Component draw() {
        TextComponent.Builder out = Component.text();
        out.append(Component.text(" " + title + " ", GOLD, TextDecoration.BOLD)).appendNewline();
        for (String note : notes) {
            out.append(Component.text(" " + note + " ", NamedTextColor.WHITE)).appendNewline();
        }
        if (!notes.isEmpty()) {
            out.appendNewline();
        }
        for (int i = 0; i < rows.size(); i++) {
            Row row = rows.get(i);
            boolean on = i == cursor;
            TextColor color = !row.enabled().getAsBoolean() ? NamedTextColor.DARK_GRAY
                    : on ? NamedTextColor.WHITE : DIM;
            out.append(Component.text(on ? " ▶ " : "    ", GOLD));
            out.append(Component.text(row.label(), color));
            String value = row.value() == null ? null : row.value().get();
            if (value != null) {
                out.append(Component.text("   ", DIM));
                out.append(Component.text(row.side() != null && on ? "◀ " + value + " ▶" : value,
                        on ? GOLD : color));
            }
            out.append(Component.text(" ")).appendNewline();
        }
        String foot = footer.get();
        if (foot != null) {
            out.appendNewline().append(Component.text(" " + foot + " ", DIM)).appendNewline();
        }
        out.append(Component.text(" W・S 選ぶ   A・D 変える   スペース 決定"
                + (back == null ? "" : "   Shift 戻る") + " ", NamedTextColor.DARK_GRAY));
        return out.build();
    }
}
