package jp.mcserver.plugin.arena;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import jp.mcserver.core.arena.Cpu;
import jp.mcserver.core.arena.Duel;
import jp.mcserver.core.arena.Ev;
import jp.mcserver.core.arena.Fighter;
import jp.mcserver.core.arena.FighterType;
import jp.mcserver.core.arena.Framing;
import jp.mcserver.core.arena.HitBox;
import jp.mcserver.core.arena.Input;
import jp.mcserver.core.arena.Move;
import jp.mcserver.core.arena.Poses;
import jp.mcserver.core.arena.Pick;
import jp.mcserver.core.arena.Practice;
import jp.mcserver.core.arena.Proj;
import jp.mcserver.core.arena.Pt;
import jp.mcserver.core.arena.State;
import jp.mcserver.core.raid.Vec3;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.TextDisplay;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 対戦1つ（練習・CPU戦・2人対戦）。
 *
 * <p>サーバーは1秒20回しか動かないが、対戦は60コマで進む。1回の中で3コマ進め、描くのは1回にする。
 * 表示の実体は、客側が前の形から次の形まで自分でつなぐので、動きは途切れない。
 */
final class Bout {

    enum Mode { PRACTICE, CPU, VERSUS }

    private enum Phase { INTRO, PLAY, END, RESULT }

    private static final int FRAMES = 3;
    private static final int BLUE = 0x5fc8ff;
    private static final int RED = 0xff4a5e;
    private static final int GOLD = 0xffb45a;
    private static final int VIOLET = 0x8a55ff;
    private static final int WHITE = 0xffffff;
    private static final int[] TINT = {0x9fe0ff, VIOLET, 0x3fe0b0, 0xa55cff, 0xb48cff, 0xff4458, 0xffd27a};

    /** 武器の跡を描き始める位置（根元からの割合）。 */
    private static final double[] TRAIL_FROM = {.45, .3, .7, .7, .55, 1, .35};
    /** 名札の高さ。角や光輪にかからない高さにする。 */
    private static final float[] TAG = {2.75f, 2.75f, 2.75f, 3.5f, 3.55f, 3.25f, 2.75f};
    private static final int TRAIL_PARTS = 3;
    /** 決着の画面は、戦いの勢いで押したボタンが当たりやすいので長めに待つ（tick）。 */
    private static final int RESULT_PAUSE = 14;

    final Mode mode;
    final Duel duel;
    final Practice practice;
    final Pick first;
    final Pick second;
    private final FightModule module;
    private final FightWorld.Slot slot;
    private final Seat[] seats;
    private final Cpu cpu;
    private final Body[] bodies = new Body[2];
    private final TextDisplay[] tags = new TextDisplay[2];
    private final Framing framing = new Framing();
    private final Sparks sparks;
    private final Legion legion;
    private final Location origin;
    private final Map<Proj, ItemDisplay> shots = new IdentityHashMap<>();
    private final List<ItemDisplay> spare = new ArrayList<>();
    /** 武器の線の、前のコマでの位置。後ろの2つは左手の武器のもの。 */
    private final Pt[][] edge = new Pt[4][];
    private final Move[] edgeMove = new Move[4];
    private final int[] edgeFrame = new int[4];
    private Phase phase;
    private int phaseFrames;
    private double slow;
    private double due;
    private double shake;
    private double[] focus;
    private Component banner;
    private Component note;
    private double bannerLeft;
    private boolean drawn;
    private boolean gone;
    private final int song = (int) (Math.random() * 100);

    Bout(FightModule module, FightWorld.Slot slot, Mode mode, Seat one, Seat two, Pick first,
         Pick second) {
        this.module = module;
        this.slot = slot;
        this.mode = mode;
        this.seats = two == null ? new Seat[] {one} : new Seat[] {one, two};
        this.origin = slot.origin();
        this.first = first;
        this.second = second;
        this.duel = new Duel(first.chr(), second.chr());
        this.cpu = mode == Mode.CPU ? new Cpu(one.settings.level) : null;
        this.practice = mode == Mode.PRACTICE ? new Practice(one.settings.level) : null;
        this.sparks = new Sparks(origin);
        this.legion = new Legion(origin, duel, sparks, new Legion.Stagehand() {
            @Override
            public void sound(String name, double x) {
                Bout.this.sound(name, x);
            }

            @Override
            public void dust(double x, double y, int count) {
                Bout.this.dust(x, y, count);
            }

            @Override
            public void shake(double power) {
                shake = Math.max(shake, power);
            }
        });
        phase = mode == Mode.PRACTICE ? Phase.PLAY : Phase.INTRO;
        if (practice != null) {
            practice.reset(duel);
        }
        for (int k = 0; k < 2; k++) {
            bodies[k] = new Body(origin, duel.f[k].chr);
            bodies[k].step(duel.f[k]); // 画面の準備を待つあいだも、立ち姿で映す
            String name = k == 0 ? "1P" : mode == Mode.VERSUS ? "2P"
                    : mode == Mode.CPU ? "CPU" : "練習相手";
            int color = k == 0 ? BLUE : RED;
            tags[k] = origin.getWorld().spawn(origin, TextDisplay.class, e -> {
                e.text(Component.text("▼" + name, TextColor.color(color)));
                e.setPersistent(false);
                e.setBillboard(Display.Billboard.CENTER);
                e.setBrightness(new Display.Brightness(15, 15));
                e.setViewRange(4);
                e.setShadowed(true);
                e.setBackgroundColor(Color.fromARGB(0));
                e.setInterpolationDuration(1);
            });
        }
        for (Seat seat : seats) {
            seat.bout = this;
        }
    }

    Sounds sounds() {
        return module.sounds;
    }

    FightWorld.Slot slot() {
        return slot;
    }

    Seat[] seats() {
        return seats;
    }

    boolean finished() {
        return phase == Phase.RESULT;
    }

    void openMenu(Seat seat) {
        if (phase != Phase.RESULT) {
            seat.open(Pages.main(module, seat));
        }
    }

    /** 練習の位置を戻す。 */
    void reposition(Seat seat) {
        if (practice != null) {
            practice.reset(duel);
            sparks.clear();
            legion.clear();
            seat.sound("ok");
        }
    }

    // ------------------------------------------------------------ 進行

    void tick() {
        // 止まっているあいだは送らない。ただし最初の姿だけは出しておく
        boolean paused = mode != Mode.VERSUS && phase != Phase.RESULT && seats[0].menu() != null;
        for (int n = 0; n < FRAMES; n++) {
            Input[] in = new Input[2];
            for (int k = 0; k < seats.length; k++) {
                in[k] = seats[k].read();
                if (gone || seats[k].bout != this) {
                    return; // メニューから、別の対戦へ移ったか元の場所へ帰った
                }
            }
            if (paused) {
                framing.step(duel, focus);
                continue;
            }
            bannerLeft--;
            due += slow > 0 ? .22 : 1;
            if (slow > 0 && --slow <= 0) {
                focus = null;
            }
            if (due >= 1) {
                due--;
                frame(in);
            }
            framing.step(duel, focus);
            shake = shake > .01 ? shake * .9 : 0;
        }
        for (Seat seat : seats) {
            seat.settle();
        }
        if (!paused || !drawn) {
            drawn = true;
            draw();
        }
        for (int k = 0; k < seats.length; k++) {
            Seat seat = seats[k];
            seat.film(origin, framing, shake);
            if (seat.ready()) {
                hud(seat);
            }
        }
        // 練習と結果の画面はロビーの曲、対戦は戦闘曲。数え始めと決着のあいだは止める
        List<Sounds.Track> songs = practice != null || phase == Phase.RESULT ? module.sounds.lobby
                : phase == Phase.PLAY ? module.sounds.battle : List.of();
        for (Seat seat : seats) {
            seat.music(songs, song);
        }
    }

    private void frame(Input[] in) {
        switch (phase) {
            case INTRO -> {
                // 客側の画面が切り替わるのを待ってから数え始める
                if (!java.util.Arrays.stream(seats).allMatch(Seat::ready)) {
                    return;
                }
                phaseFrames++;
                for (Fighter f : duel.f) {
                    f.sf++;
                }
                switch (phaseFrames) {
                    case 30 -> count("3");
                    case 75 -> count("2");
                    case 120 -> count("1");
                    case 165 -> {
                        banner("GO!", GOLD, null, 40);
                        sound("go", 0);
                        phase = Phase.PLAY;
                    }
                    default -> { }
                }
            }
            case RESULT -> duel.f[0].sf++;
            default -> {
                if (phase == Phase.END && ++phaseFrames >= 130) {
                    result();
                    return;
                }
                boolean play = phase == Phase.PLAY;
                Input one = play ? in[0] : new Input();
                Input two = !play ? new Input() : practice != null ? practice.dummy(duel)
                        : cpu != null ? cpu.think(duel, duel.f[1]) : in[1];
                duel.step(one, two);
                List<Ev> events = List.copyOf(duel.ev);
                duel.ev.clear();
                for (Ev e : events) {
                    if (practice != null) {
                        practice.record(e);
                    }
                    happen(e);
                }
                if (practice != null) {
                    practice.tick(duel);
                }
            }
        }
        if (phase == Phase.RESULT) {
            duel.f[1].sf++;
        }
        for (int k = 0; k < 2; k++) {
            bodies[k].step(duel.f[k]);
            trail(k);
        }
        if (phase != Phase.RESULT) {
            legion.step();
        }
        sparks.step(1);
    }

    private void count(String text) {
        banner(text, WHITE, null, 40);
        sound("tick", 0);
    }

    private void banner(String text, int color, String below, int frames) {
        banner = Component.text(text, TextColor.color(color), TextDecoration.BOLD);
        note = below == null ? null : Component.text(below, NamedTextColor.WHITE);
        bannerLeft = frames;
    }

    private void result() {
        phase = Phase.RESULT;
        bannerLeft = 0;
        slow = 0;
        duel.proj.clear();
        duel.silk.clear();
        sparks.clear();
        legion.clear();
        Fighter winner = duel.winner;
        for (int i = 0; i < 2; i++) {
            Fighter f = duel.f[i];
            boolean win = winner == null || f == winner;
            f.enter(win ? State.WIN : State.LOSE);
            f.x = f.px = win ? winner == null && i == 1 ? 1 : -1.6 : 2.2;
            f.y = f.py = 0;
            f.face = winner != null && !win || winner == null && i == 1 ? -1 : 1;
            f.inv = 0;
            f.hitlag = 0;
        }
        focus = new double[] {.4, 1.5};
        for (Seat seat : seats) {
            seat.open(Pages.result(module, seat), RESULT_PAUSE);
        }
    }

    // ------------------------------------------------------------ 起きたこと

    private void sound(String name, double x) {
        for (Seat seat : seats) {
            if (seat.ready()) {
                module.sounds.play(seat.player, seat.ear(), name, (x - framing.x) / 12);
            }
        }
    }

    private void dust(double x, double y, int count) {
        origin.getWorld().spawnParticle(Particle.DUST_PLUME, origin.clone().add(x, y + .1, .4),
                count, .25, .03, .15, .02, null, true);
    }

    private static int side(Fighter f) {
        return f.idx == 1 ? RED : BLUE;
    }

    /** 元のゲームの演出の割り当てに合わせる。 */
    private void happen(Ev e) {
        Fighter f = e.f;
        double x = e.x;
        double y = e.y;
        if (legion.happen(e)) {
            return;
        }
        switch (e.t) {
            case "swing" -> {
                String id = e.m.id;
                sound(id.endsWith("smash") || id.equals("sspecial") || id.equals("uspecial")
                        ? "swing1" : "swing0", x);
            }
            case "hit" -> {
                double k = Math.clamp(e.d / 20, .12, 1);
                int tint = e.a == null ? GOLD : TINT[e.a.chr];
                sound((e.a != null && e.a.chr == 2 ? "blow" : "hit") + Math.min(4, (int) (k * 4.99))
                        + (e.big || e.lethal ? 1 : 0), x);
                sparks.flash(x, y, WHITE, .5 + k * 1.1, 8 + (int) (k * 5));
                sparks.burst(x, y, GOLD, 4 + (int) (k * 5), .7 + k * 1.3, 10 + (int) (k * 6));
                sparks.burst(x, y, tint, 3 + (int) (k * 3), .5 + k, 12 + (int) (k * 6));
                if (e.big || e.kb > 110) {
                    shake = Math.max(shake, .1 + k * .25);
                }
                if (e.lethal) {
                    shake = .45;
                    sparks.ring(x, y, 0xffd9b0, 3.4, 18);
                    if (e.last) {
                        slow = 46;
                        focus = new double[] {x, y};
                        sound("blast", x);
                    }
                }
            }
            case "block" -> {
                sound(e.perfect ? "block1" : "block0", x);
                sparks.flash(x, y, e.perfect ? WHITE : side(f), e.perfect ? 1.5 : .9, 10);
                sparks.burst(x, y, WHITE, 4, .6, 9);
            }
            case "counter" -> {
                sound("counter", x);
                sparks.ring(x, y, WHITE, 3, 22);
                sparks.flash(x, y, BLUE, 1.8, 16);
                banner("反撃", BLUE, null, 40);
            }
            case "jump" -> {
                sound("jump", x);
                dust(x, y, 4);
            }
            case "djump" -> {
                sound("djump", x);
                sparks.burst(x, y + .1, TINT[f.chr], 5, .7, 10);
            }
            case "land" -> {
                sound("land", x);
                dust(x, y, 3);
            }
            case "dashstart", "stepfx" -> dust(x, y, 3);
            case "step" -> {
                sound("swing1", x);
                dust(x, y, 4);
            }
            case "dodge" -> sound("jump", x);
            case "ledge" -> {
                sound("ledge", x);
                sparks.flash(x + f.face * .4, y + 1.7, WHITE, .7, 9);
            }
            case "grab" -> {
                sound("grab", x);
                sparks.flash(x, y, WHITE, .7, 8);
            }
            case "charge" -> sound("charge", f.x);
            case "spawn" -> {
                sound("javelin".equals(e.kind) ? "javelin" : "spawn", x);
                if ("javelin".equals(e.kind)) {
                    sparks.ring(x + f.face * 1.4, y + 1.6, BLUE, 1, 12);
                }
            }
            case "fire" -> {
                sound("shot", x);
                sparks.flash(x, y, VIOLET, .5, 8);
            }
            case "stick" -> {
                sound("stick", x);
                sparks.burst(x, .1, VIOLET, 4, .6, 10);
            }
            case "blink", "blinkout" -> {
                sound("blink", x);
                sparks.flash(x, y + 1.1, f.chr == 1 ? VIOLET : TINT[f.chr], 1.8, 14);
                sparks.burst(x, y + 1.1, TINT[f.chr], 8, 1.4, 16);
            }
            case "break" -> {
                sound("brk", x);
                sparks.burst(x, y + 1.2, side(f), 12, 1.8, 20);
                sparks.ring(x, y + 1.2, WHITE, 3, 22);
                shake = .3;
                banner("ガードブレイク", GOLD, null, 50);
            }
            case "bounce", "downed" -> {
                sound("land", x);
                dust(x, y, 8);
                shake = Math.max(shake, .1);
            }
            case "tech" -> {
                sound("ledge", x);
                dust(x, y, 6);
            }
            case "respawn" -> sparks.beam(x, y - .2, Math.PI / 2, 1.6, 14, side(f), 30);
            case "ko" -> {
                sound("ko", 0);
                shake = .7;
                double a = e.side != 0 ? e.side > 0 ? Math.PI : 0 : e.top ? -Math.PI / 2
                        : Math.PI / 2;
                sparks.beam(x, y, a, 4, 26, side(f), 44);
                sparks.burst(x, y, side(f), 8, 3, 30);
            }
            case "over" -> {
                phase = Phase.END;
                phaseFrames = 0;
                slow = Math.max(slow, 30);
                sound("game", 0);
                banner("time".equals(e.why) ? "TIME UP" : "GAME!", GOLD, null, 200);
            }
            default -> { }
        }
    }

    /** 武器が通った跡。当たり判定のある前後だけ描く。 */
    private void trail(int k) {
        Fighter f = duel.f[k];
        trail(f, k, false);
        if (f.chr == FighterType.ATTENDANT) {
            trail(f, k + 2, true);
        }
    }

    private void trail(Fighter f, int k, boolean second) {
        if (f.state != State.ATTACK || f.hitlag > 0) {
            if (f.state != State.ATTACK) {
                edge[k] = null;
            }
            return;
        }
        Move m = f.move;
        boolean live = false;
        for (HitBox h : m.hits) {
            live |= h.t == 'w' && (second ? h.hand > 0 : h.hand != 1) && f.sf >= h.a - 2 && f.sf <= h.b + 1;
        }
        if (!live) {
            edge[k] = null;
            return;
        }
        boolean joined = edge[k] != null && edgeMove[k] == m && f.sf > edgeFrame[k]
                && f.sf <= edgeFrame[k] + 2;
        int color = f.idx == 1 && duel.f[0].chr == f.chr ? RED : TINT[f.chr];
        Pt a = null;
        Pt b = null;
        // 振りは弧を描く。1コマの間も刻んで、角張らないようにする
        for (int part = joined ? TRAIL_PARTS - 1 : 0; part >= 0; part--) {
            a = new Pt();
            b = new Pt();
            double back = part / (double) TRAIL_PARTS;
            float[] p = Poses.eval(m, f.sf - back * (f.sf - edgeFrame[k]));
            if (second) {
                Poses.secondSeg(f, p, TRAIL_FROM[f.chr], 1.02, a, b);
            } else {
                Poses.weaponSeg(f, p, TRAIL_FROM[f.chr], 1.02, a, b);
            }
            if (joined) {
                sparks.trail(edge[k][0].x, edge[k][0].y, edge[k][1].x, edge[k][1].y, a.x, a.y,
                        b.x, b.y, color);
                edge[k] = new Pt[] {a, b};
            }
        }
        edge[k] = new Pt[] {a, b};
        edgeMove[k] = m;
        edgeFrame[k] = f.sf;
    }

    // ------------------------------------------------------------ 描く

    private void draw() {
        for (int k = 0; k < 2; k++) {
            Fighter f = duel.f[k];
            bodies[k].draw(f, true);
            bodies[k].glow(glow(f));
            boolean gone = f.state == State.DEAD || phase == Phase.RESULT;
            TextDisplay tag = tags[k];
            jp.mcserver.plugin.Glide.to(tag, new Transformation(
                    new Vector3f((float) f.x, (float) f.y + TAG[f.chr], 0), new Quaternionf(),
                    new Vector3f(gone ? 0 : 1.1f), new Quaternionf()), 1);
        }
        shots();
        legion.draw();
        sparks.draw();
    }

    /** 無敵・ため・構えを輪郭の色で知らせる。 */
    private static Color glow(Fighter f) {
        boolean attack = f.state == State.ATTACK;
        if (attack && f.move.counter != null && f.sf >= f.move.counter[0]
                && f.sf <= f.move.counter[1]) {
            return Color.fromRGB(BLUE);
        }
        if (attack && f.move.chargeMax > 0 && f.charge > 0 && f.sf <= f.move.chargeF + 1) {
            return Color.fromRGB(GOLD);
        }
        if (f.state == State.RESPAWN || f.inv > 2) {
            return Color.WHITE;
        }
        return f.state == State.BREAK ? Color.YELLOW : null;
    }

    private void shots() {
        for (var it = shots.entrySet().iterator(); it.hasNext(); ) {
            var entry = it.next();
            Proj p = entry.getKey();
            if (!duel.proj.contains(p)) {
                if (Legion.owns(p)) {
                    it.remove();
                    if (phase == Phase.PLAY) {
                        legion.gone(p);
                    }
                    continue;
                }
                ItemDisplay e = entry.getValue();
                it.remove();
                Body.hide(e);
                spare.add(e);
                if (phase == Phase.PLAY) {
                    sparks.burst(p.x, p.y, "javelin".equals(p.kind) ? BLUE : VIOLET, 4, .5, 9);
                }
            }
        }
        for (Proj p : duel.proj) {
            if (Legion.owns(p)) {
                shots.putIfAbsent(p, null); // 消えた瞬間を知るために覚えておくだけ
                continue;
            }
            Body body = bodies[p.o.idx];
            boolean fresh = !shots.containsKey(p);
            ItemDisplay e = shots.computeIfAbsent(p, q -> {
                for (int i = 0; i < spare.size(); i++) {
                    if (model(spare.get(i)) == body.weaponModel()) {
                        return spare.remove(i);
                    }
                }
                return Body.display(origin, body.weaponModel());
            });
            double a = p.angle();
            Vec3 tip = new Vec3(Math.cos(a), Math.sin(a), 0);
            Vec3 up = tip.times(-1);
            Vec3 thin = new Vec3(0, 0, 1);
            double length = p.len * (1 + p.pow * .6);
            float scale = (float) body.weaponScale(length);
            jp.mcserver.plugin.Glide.to(e, new Transformation(
                    new Vector3f((float) (p.x - tip.x() * length / 2),
                            (float) (p.y - tip.y() * length / 2), .1f),
                    Body.rotation(up.cross(thin), up, thin), new Vector3f(scale),
                    new Quaternionf()), fresh ? 0 : 1);
            if (fresh) {
                e.setGlowColorOverride(Color.fromRGB(side(p.o)));
                e.setGlowing(true);
            }
        }
    }

    private static int model(ItemDisplay e) {
        return e.getItemStack().getItemMeta().getCustomModelData();
    }

    private void hud(Seat seat) {
        Hud hud = seat.hud;
        Menu menu = seat.menu();
        boolean result = phase == Phase.RESULT;
        for (int k = 0; k < 2; k++) {
            Fighter f = duel.f[k];
            hud.show(k == 0 ? Hud.Place.ONE : Hud.Place.TWO, result ? null : percent(f));
            hud.show(k == 0 ? Hud.Place.ONE_NAME : Hud.Place.TWO_NAME, result ? null : plate(k));
        }
        if (practice == null && !result) {
            int left = Math.max(0, duel.time - duel.t + 59) / 60;
            hud.show(Hud.Place.TIMER, Component.text(String.format("%d:%02d", left / 60, left % 60),
                    left <= 30 ? NamedTextColor.RED : NamedTextColor.WHITE, TextDecoration.BOLD));
        } else {
            hud.show(Hud.Place.TIMER, null);
        }
        boolean shows = bannerLeft > 0 && menu == null;
        hud.show(Hud.Place.BANNER, shows ? banner : null);
        hud.show(Hud.Place.NOTE, shows ? note : null);
        boolean info = practice != null && seat.settings.info && menu == null;
        hud.show(Hud.Place.INFO, info ? info(seat) : null, 9);
        hud.show(Hud.Place.HINT, menu != null ? null : Component.text(
                practice != null ? "Q か 9 メニュー　　1 位置を戻す"
                        + (module.waiting(seat) ? "　　対戦相手を待っています" : "")
                        : "Q か 9 メニュー", Menu.DIM));
        hud.show(Hud.Place.PANEL, menu == null || menu.isAside() ? null : menu.draw(),
                menu == null ? 0 : menu.lines());
        hud.show(Hud.Place.SIDE, menu == null || !menu.isAside() ? null : menu.draw(),
                menu == null ? 0 : menu.lines());
    }

    private static Component percent(Fighter f) {
        if (f.state == State.DEAD && f.stocks <= 0) {
            return Component.text("—", NamedTextColor.DARK_GRAY);
        }
        double k = Math.clamp(f.dmg / 150, 0, 1);
        int green = (int) (255 - 190 * k);
        int blue = (int) (255 * Math.max(0, 1 - k * 2.2));
        return Component.text((int) f.dmg + "%", TextColor.color(k > .9 ? 210 : 255, green, blue),
                TextDecoration.BOLD);
    }

    private Component plate(int k) {
        Fighter f = duel.f[k];
        TextComponent.Builder out = Component.text();
        out.append(Component.text(name(k), TextColor.color(side(f))));
        if (f.chr == FighterType.ATTENDANT) { // いま握っている武器で、使える技が変わる
            out.append(Component.text("  " + f.arm.title, TextColor.color(TINT[f.chr])));
        }
        if (practice == null) {
            out.append(Component.text("  " + "●".repeat(Math.max(0, f.stocks)),
                    NamedTextColor.WHITE));
        }
        if (f.shield < 49.5) {
            int left = (int) Math.ceil(f.shield / 10);
            out.append(Component.text("  盾" + "▮".repeat(Math.max(0, left))
                    + "▯".repeat(5 - Math.max(0, left)), Menu.DIM));
        }
        return out.build();
    }

    String name(int k) {
        return k < seats.length ? seats[k].player.getName()
                : FighterType.ALL[duel.f[k].chr].name + (cpu != null
                        ? " CPU" + seats[0].settings.level : "");
    }

    private Component info(Seat seat) {
        Fighter v = duel.f[1];
        TextComponent.Builder out = Component.text();
        String move = practice.moveName();
        line(out, "技", move.isEmpty() ? "—" : move);
        line(out, "コマ", move.isEmpty() ? "—" : practice.moveFrames());
        line(out, "有利", practice.advantage());
        line(out, "与えた", String.format("%.1f%%", practice.lastDamage()));
        line(out, "ふっとばし", String.format("%.0f", practice.lastKnock()));
        line(out, "連続", practice.comboHits() + " 回  " + String.format("%.1f%%",
                practice.comboDamage()));
        line(out, "相手", Practice.ACTIONS[practice.action]);
        line(out, "相手の%", String.format("%.1f%%", v.dmg));
        out.append(Component.text(" コントローラー  ", Menu.DIM)).append(Component.text(
                seat.link.connected() ? "つながっています " : "なし ", NamedTextColor.WHITE));
        return out.build();
    }

    private static void line(TextComponent.Builder out, String name, String value) {
        out.append(Component.text(" " + name + "  ", Menu.DIM))
                .append(Component.text(value + " ", NamedTextColor.WHITE)).appendNewline();
    }

    // ------------------------------------------------------------ 片付け

    /** 出したものをすべて消す。舞台は呼んだ側が返す。 */
    void remove() {
        gone = true;
        for (int k = 0; k < 2; k++) {
            bodies[k].remove();
            tags[k].remove();
        }
        shots.values().stream().filter(java.util.Objects::nonNull).forEach(Entity::remove);
        shots.clear();
        spare.forEach(Entity::remove);
        spare.clear();
        sparks.remove();
        legion.remove();
    }

}
