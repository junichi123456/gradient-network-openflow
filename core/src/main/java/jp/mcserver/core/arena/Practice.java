package jp.mcserver.core.arena;

/**
 * 練習モード。残機も時間切れもなく、相手の動きとダメージを決めて、技の間合い・コマ数・
 * つながりを確かめる。決まりごとは元のゲームと同じである。
 */
public final class Practice {

    public static final String[] ACTIONS =
            {"立つ", "しゃがむ", "ジャンプ", "ガード", "その場回避", "CPU"};
    public static final String[] DAMAGES =
            {"ためる", "0%に戻す", "50%に戻す", "100%に戻す", "150%に戻す"};
    private static final int[] DAMAGE = {0, 0, 50, 100, 150};

    public int action;
    public int damage = 1;

    private final Cpu cpu;
    private int count;
    private int idle;
    private int comboHits;
    private double comboDamage;
    private double lastDamage;
    private double lastKnock;
    private Move move;
    private String advantage = "—";
    private boolean measuring;
    private int mine;
    private int theirs;

    public Practice(int cpuLevel) {
        cpu = new Cpu(cpuLevel);
    }

    /** 2人を開始位置へ戻す。 */
    public void reset(Duel duel) {
        duel.free = true;
        duel.proj.clear();
        duel.silk.clear();
        duel.ev.clear();
        comboHits = 0;
        comboDamage = lastDamage = lastKnock = 0;
        advantage = "—";
        measuring = false;
        move = null;
        for (Fighter f : duel.f) {
            f.enter(State.IDLE);
            f.victim = null;
            f.pend = null;
            f.x = f.px = f.idx == 1 ? 1.6 : -1.6;
            f.y = f.py = 0;
            f.vx = f.vy = f.kx = f.ky = 0;
            f.face = f.idx == 1 ? -1 : 1;
            f.ground = Stage.MAIN;
            f.dmg = f.idx == 1 ? DAMAGE[damage] : 0;
            f.shield = 50;
            f.jumps = 1;
            f.floatT = f.c.hover;
            f.sideUsed = f.glided = f.dodgeUsed = f.tumble = f.ff = f.limp = false;
            f.inv = f.hitlag = f.stun = f.flip = f.ledgeN = f.ledgeCd = f.dead = f.dropT = 0;
            f.combo = f.comboT = f.bound = f.safeT = 0;
            java.util.Arrays.fill(f.buf, 0);
        }
    }

    /** 相手の入力を作る。 */
    public Input dummy(Duel duel) {
        Input i = new Input();
        Fighter f = duel.f[1];
        Fighter o = duel.f[0];
        count++;
        if (action == 5) {
            return cpu.think(duel, f);
        }
        if (f.state == State.RESPAWN) {
            i.x = f.sf > 41 ? -.3 : 0;
            return i;
        }
        if (f.state == State.LEDGE) {
            i.y = f.sf % 2;
            return i;
        }
        if (f.state == State.IDLE && f.hitlag == 0 && Math.abs(o.x - f.x) > .2) {
            f.face = Calc.sgn(o.x - f.x);
        }
        switch (action) {
            case 1 -> i.y = -1;
            case 2 -> i.k[Input.JUMP] = count % 90 < 12;
            case 3 -> {
                i.k[Input.SHIELD] = true;
                if (f.state != State.SHSTUN) {
                    f.shield = 50;
                }
            }
            case 4 -> {
                int q = count % 55;
                i.k[Input.SHIELD] = q < 12;
                i.y = q > 5 && q < 9 ? -1 : 0;
                f.shield = 50;
            }
            default -> { }
        }
        if (f.ground != Stage.MAIN && f.ground != null && action == 1) {
            i.y = -.55;
        }
        return i;
    }

    private static boolean free(Fighter f) {
        return f.hitlag == 0 && (f.ground != null || f.state == State.AIR)
                && switch (f.state) {
                    case IDLE, WALK, RUN, CROUCH, AIR, SHIELD -> true;
                    default -> false;
                };
    }

    /** 起きたことを1つ記録する。 */
    public void record(Ev e) {
        if (e.t.equals("swing") && e.f.idx == 0) {
            move = e.m;
            advantage = "—";
            lastDamage = lastKnock = 0;
        } else if (e.t.equals("hit") && e.a != null && e.a.idx == 0) {
            if (e.combo <= 1) {
                comboHits = 0;
                comboDamage = 0;
            }
            comboHits++;
            comboDamage += e.d;
            lastDamage = e.d;
            lastKnock = e.kb;
            measuring = true;
            mine = theirs = -1;
        } else if (e.t.equals("block") && e.f.idx == 1) {
            measuring = true;
            mine = theirs = -1;
            lastDamage = lastKnock = 0;
        }
    }

    /** 1コマの終わりに呼ぶ。有利不利を測り、落ち着いた相手のダメージを戻す。 */
    public void tick(Duel duel) {
        Fighter a = duel.f[0];
        Fighter v = duel.f[1];
        if (measuring) {
            if (mine < 0 && free(a)) {
                mine = duel.t;
            }
            if (theirs < 0 && free(v)) {
                theirs = duel.t;
            }
            if (mine >= 0 && theirs >= 0) {
                int gain = theirs - mine;
                advantage = gain > 0 ? "+" + gain : Integer.toString(gain);
                measuring = false;
            }
        }
        boolean calm = v.hitlag == 0 && (v.state == State.AIR || v.ground != null && v.pend == null
                && switch (v.state) {
                    case IDLE, CROUCH, SHIELD, WALK, RUN, SQUAT, LAND -> true;
                    default -> false;
                });
        if (v.state == State.RESPAWN) {
            v.dmg = DAMAGE[damage];
        }
        idle = calm ? idle + 1 : 0;
        if (damage > 0 && idle > 24) {
            v.dmg = DAMAGE[damage];
        }
    }

    /** 直前に出した技の名前。まだなら空。 */
    public String moveName() {
        return move == null ? "" : move.name;
    }

    /** 技の発生（最初に当たるコマ）と全体のコマ数。 */
    public String moveFrames() {
        if (move == null) {
            return "";
        }
        int first = Integer.MAX_VALUE;
        for (HitBox h : move.hits) {
            first = Math.min(first, h.a);
        }
        return (first == Integer.MAX_VALUE ? "" : "発生 " + first + " / ") + "全体 " + move.dur;
    }

    /** 当てたあと・ガードさせたあと、どちらが何コマ早く動けるか。 */
    public String advantage() {
        return advantage;
    }

    public int comboHits() {
        return comboHits;
    }

    public double comboDamage() {
        return comboDamage;
    }

    public double lastDamage() {
        return lastDamage;
    }

    public double lastKnock() {
        return lastKnock;
    }
}
