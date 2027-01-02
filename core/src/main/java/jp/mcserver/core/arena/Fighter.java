package jp.mcserver.core.arena;

import java.util.*;
import java.util.function.*;

/** 対戦する1人。1コマずつ、状態・入力・物理を進める。 */
public final class Fighter {

    public Duel game;
    public int idx, chr;
    public FighterType c;
    /** 追憶の近衛の、いまの武器。ほかのキャラでは使わない。 */
    public FighterType.Arm arm = FighterType.Arm.TWIN;
    public double x, y, px, py, vx, vy, kx, ky, dmg, shield = 50, walk, bdx, bdy, ctr, aimA, aimV;
    public int face, rollDir, kdir = 1, face0;
    public State state = State.IDLE;
    public int sf,
            jumps = 1,
            stocks,
            inv,
            hitlag,
            stun,
            charge,
            flip,
            ledgeN,
            ledgeCd,
            dead,
            dropT,
            techT,
            combo,
            comboT,
            tapT,
            sideTap,
            freshDJ,
            stepN,
            lag,
            ledgeSide,
            mash,
            hitIds,
            floatT,
            jumpHeld,
            bound,
            safeT;
    public Plat ground = Stage.MAIN;
    public boolean tumble,
            sideUsed,
            dodgeUsed,
            downTap,
            landed,
            fromGround,
            stepEnd,
            climbAtk,
            ff,
            fired,
            limp,
            leapAir,
            glided;
    public double glideX, glideY;
    /** つなぎの一撃を、いまの連続の中でもう当てたか。 */
    boolean linked;
    /** 床へ叩きつけた相手。跳ね返って、その頭上へ来る。 */
    Fighter slam;
    public int glideT;
    public Move move;
    public Input inp = new Input(), old = new Input();
    public int[] buf = new int[Input.COUNT];
    /** 先行入力。十字キーの強攻撃と、最小のジャンプ。 */
    private int strongT, strongX, strongY, hopT;
    /** いまの踏み切りが、最小のジャンプのものか。 */
    private boolean hopping;
    /** 攻撃・必殺技を押したときの向き。 */
    private final double[] saidX = new double[Input.COUNT], saidY = new double[Input.COUNT];
    private static final int LATE = 3;
    public Pend pend;
    public Stat stat = new Stat();
    public Fighter victim;
    public char throwDir = 'f';

    public Fighter(Duel g, int i, int ch) {
        game = g;
        idx = i;
        chr = ch;
        c = FighterType.ALL[ch];
        x = px = i == 1 ? 3.4 : -3.4;
        face = i == 1 ? -1 : 1;
        stocks = g.stocks;
        floatT = c.hover;
    }

    /** いま使える技。近衛は武器ごとに変わる。 */
    public Map<String, Move> kit() {
        return chr == FighterType.ATTENDANT
                ? MoveTable.ARM_MOVES[arm.ordinal()] : MoveTable.MOVES[chr];
    }

    /** 技以外の姿勢。 */
    Map<String, float[]> poses() {
        return chr == FighterType.ATTENDANT
                ? MoveTable.ARM_POSES[arm.ordinal()] : MoveTable.POSES[chr];
    }

    /** いまの武器の、握りから切っ先までの長さ。 */
    public double length() {
        return chr == FighterType.ATTENDANT ? arm.len : c.len;
    }

    /** 次の武器へ持ち替える。 */
    private void rotate() {
        arm = arm.next();
        emit("arm");
    }

    public void enter(State st) {
        state = st;
        sf = 0;
        if (st != State.ATTACK) move = null;
    }

    boolean take(int k) {
        if (buf[k] > 0) {
            buf[k] = 0;
            return true;
        }
        return false;
    }

    Ev emit(String t) {
        var e = new Ev().t(t).f(this).x(x).y(y);
        game.ev.add(e);
        return e;
    }

    public String moveId() {
        return move == null ? "" : move.id;
    }

    boolean pressedAny(Input i, Input o) {
        for (int k = 0; k < Input.COUNT; k++) if (i.k[k] && !o.k[k]) return true;
        return i.hop && !o.hop || strongPressed(i, o);
    }

    private static boolean strongPressed(Input i, Input o) {
        return i.tx != 0 && i.tx != o.tx || i.ty != 0 && i.ty != o.ty;
    }

    private boolean takeStrong() {
        boolean on = strongT > 0;
        strongT = 0;
        return on;
    }

    /** ボタンの先行入力が働く時点の向き。スティックをもう戻していたら、押したときの向きを使う。 */
    private double sayX(int k) {
        return inp.assist && Calc.hypot(inp.x, inp.y) < .3 ? saidX[k] : inp.x;
    }

    private double sayY(int k) {
        return inp.assist && Calc.hypot(inp.x, inp.y) < .3 ? saidY[k] : inp.y;
    }

    /** 最小のジャンプの初速。空中Nの攻撃判定がちょうど出きる高さにする。 */
    public double hopSpeed() {
        int last = 0;
        for (HitBox h : kit().get("nair").hits) last = Math.max(last, h.b);
        return (last + 4) * c.grav / 2;
    }

    private void hop() {
        hopT = 0;
        enter(State.SQUAT);
        hopping = true;
    }

    /**
     * 出したばかりの技を、ほんの少し遅れて届いた入力に合わせて出し直す。同時に押したつもりでも
     * 数コマずれるため。
     */
    private boolean amend(Input i) {
        if (!i.assist || sf > LATE) return false;
        if (hopT > 0 && ground != null && !move.special && move.chargeMax == 0) {
            buf[Input.ATTACK] = 7;
            hop();
            return true;
        }
        boolean aimed = Math.abs(i.x) > .4 || Math.abs(i.y) > .5;
        if (aimed && "nspecial".equals(move.id)) return special();
        if (aimed && "jab".equals(move.id)) {
            tilt(i.x, i.y);
            return true;
        }
        return false;
    }

    private void tilt(double x, double y) {
        if (y > .5) start("utilt");
        else if (y < -.5) start("dtilt");
        else {
            face = Calc.sgn(x);
            start("ftilt");
        }
    }

    public void feed(Input i) {
        old = inp;
        inp = i;
        for (int k = 0; k < Input.COUNT; k++) {
            if (buf[k] > 0) buf[k]--;
            if (i.k[k] && !old.k[k]) {
                buf[k] = 7;
                saidX[k] = i.x;
                saidY[k] = i.y;
            }
        }
        if (hopT > 0) hopT--;
        if (i.hop && !old.hop) hopT = 7;
        if (strongT > 0) strongT--;
        if (strongPressed(i, old)) { // 斜めに触れたときは、あとから押した方を採る
            boolean side = i.tx != 0 && i.tx != old.tx;
            strongT = 7;
            strongX = side ? i.tx : 0;
            strongY = side ? 0 : i.ty;
        }
        if (i.tapJump) { // 上キーでのジャンプは 3F 待ち、同時押しの「上＋必殺」「上＋攻撃」を優先する
            if (i.y > .6 && old.y <= .6) tapT = 3;
            if (tapT > 0) {
                if (buf[Input.SPECIAL] > 0
                        || buf[Input.ATTACK] > 0
                        || buf[Input.SMASH] > 0
                        || buf[Input.GRAB] > 0) tapT = 0;
                else if (--tapT == 0) buf[Input.JUMP] = 7;
            }
        }
        jumpHeld = i.k[Input.JUMP] || (i.tapJump && i.y > .6) ? jumpHeld + 1 : 0;
        if (i.k[Input.SHIELD] && !old.k[Input.SHIELD]) techT = 20;
        else if (techT > 0) techT--;
        // 左右を入れた瞬間（逆方向への切り返しも含む）。ガードと数フレームずれても回避になる
        if (Math.abs(i.x) > .6 && (Math.abs(old.x) <= .6 || i.x * old.x < 0)) {
            sideTap = 5;
            face0 = face;
        } else if (sideTap > 0) sideTap--;
        downTap = i.y < -.6 && old.y >= -.6;
    }

    public void start(String id) {
        var m = kit().get(id);
        enter(State.ATTACK);
        move = m;
        charge = 0;
        hitIds = 0;
        fired = false;
        landed = false;
        if (m.once) sideUsed = ground == null; // 1回だけなのは空中。地上では着地を待たずに続けて出せる
        fromGround = ground != null;
        emit("swing").m = m;
    }

    boolean special() {
        double x = sayX(Input.SPECIAL), y = sayY(Input.SPECIAL);
        if (y > .5) {
            if (freshDJ > 0) jumps++;
            start("uspecial");
            return true;
        }
        if (y < -.5) {
            start("dspecial");
            return true;
        }
        if (Math.abs(x) > .4) {
            if (sideUsed && ground == null) return false;
            face = Calc.sgn(x);
            start("sspecial");
            return true;
        }
        if (Math.abs(x) > .2) face = Calc.sgn(x);
        start("nspecial");
        return true;
    }

    boolean groundAct() {
        var i = inp;
        if (buf[Input.SPECIAL] > 0 && special()) {
            buf[Input.SPECIAL] = 0;
            return true;
        }
        if (hopT > 0) {
            hop();
            return true;
        }
        if (takeStrong()) {
            tilt(strongX, strongY);
            return true;
        }
        if (take(Input.GRAB)) {
            if (Math.abs(i.x) > .4) face = Calc.sgn(i.x);
            enter(State.GRAB);
            emit("grabtry");
            return true;
        }
        boolean flick = i.flick && buf[Input.ATTACK] > 0;
        if (take(Input.SMASH) || flick) {
            buf[Input.ATTACK] = 0;
            if (i.y > .5) start("usmash");
            else if (i.y < -.5) start("dsmash");
            else {
                if (Math.abs(i.x) > .4) face = Calc.sgn(i.x);
                start("fsmash");
            }
            return true;
        }
        if (take(Input.ATTACK)) {
            double x = sayX(Input.ATTACK), y = sayY(Input.ATTACK);
            if (Math.abs(y) <= .5 && state == State.RUN && sf > 12) start("dash");
            else if (Math.abs(x) > .4 || Math.abs(y) > .5) tilt(x, y);
            else start("jab");
            return true;
        }
        if (take(Input.JUMP)) {
            enter(State.SQUAT);
            hopping = false;
            return true;
        }
        return false;
    }

    boolean airAct() {
        var i = inp;
        if (buf[Input.SPECIAL] > 0 && special()) {
            buf[Input.SPECIAL] = 0;
            return true;
        }
        boolean strong = strongT > 0;
        if (strong || buf[Input.ATTACK] > 0 || buf[Input.SMASH] > 0) {
            int k = buf[Input.ATTACK] > 0 ? Input.ATTACK : Input.SMASH;
            double fx = (strong ? strongX : sayX(k)) * face, y = strong ? strongY : sayY(k);
            strongT = buf[Input.ATTACK] = buf[Input.SMASH] = 0;
            if (y > .5) start("uair");
            else if (y < -.5) start("dair");
            else if (fx > .4) start("fair");
            else if (fx < -.4) start("bair");
            else start("nair");
            return true;
        }
        if (buf[Input.SHIELD] > 0 && !dodgeUsed) {
            buf[Input.SHIELD] = 0;
            dodgeUsed = true;
            enter(State.AIRDODGE);
            double l = Calc.hypot(i.x, i.y);
            if (l > .4) {
                vx = i.x / l * .2;
                vy = i.y / l * .2;
            } else vy = Math.max(vy, .02);
            emit("dodge");
            return true;
        }
        if (buf[Input.JUMP] > 0 && jumps > 0) {
            buf[Input.JUMP] = 0;
            jumps--;
            vy = c.djump;
            vx = i.x * c.airs;
            ky = 0;
            flip = 24;
            freshDJ = 8;
            enter(State.AIR);
            emit("djump");
            return true;
        }
        return false;
    }

    /* 玉座: 空中でジャンプを押し続けると浮いて左右に動ける。昇りきるのを待って座る。時間は足場か崖に触れるまで合計で数え、上必殺技のあと（limp）は座っても技は出せない */
    static final double FloatV = .09;
    static final int FloatHold = 10;

    void tryFloat() {
        if (floatT <= 0 || jumpHeld < FloatHold || vy > .05) return;
        limp = state == State.HELPLESS;
        enter(State.FLOAT);
        ff = false;
        flip = 0;
        emit("float");
    }

    void startStep() {
        rollDir = Calc.sgn(inp.x);
        face = face0;
        sideTap = 0;
        stepN = 0;
        stepEnd = false;
        enter(State.STEP);
        emit("step");
    }

    void release() {
        enter(ground != null ? State.IDLE : State.AIR);
    } // 地上なら待機、空中なら空中へ

    boolean grav, ctl;
    double fric;

    public void step() {
        if (state == State.DEAD) {
            if (--dead <= 0 && stocks > 0) respawn();
            return;
        }
        if (hitlag > 0) {
            if (--hitlag == 0 && pend != null) launch();
            px = x;
            py = y;
            return;
        }
        var i = inp;
        px = x;
        py = y;
        sf++;
        if (inv > 0) inv--;
        if (flip > 0) flip--;
        if (ledgeCd > 0) ledgeCd--;
        if (dropT > 0) dropT--;
        if (freshDJ > 0) freshDJ--;
        if (comboT > 0) comboT--;
        if (comboT == 0 && state != State.HIT) combo = 0;
        if (state != State.SHIELD && state != State.SHSTUN) shield = Math.min(50, shield + .09);
        grav = true;
        fric = .012;
        ctl = false;
        State S = state;
        switch (S) {
            case State.IDLE:
            case State.WALK:
            case State.RUN:
            case State.CROUCH:
                if (!groundAct()) {
                    double ax = Math.abs(i.x);
                    if (i.k[Input.SHIELD] && sideTap > 0 && !old.k[Input.SHIELD]) startStep();
                    else if (i.k[Input.SHIELD]) {
                        enter(State.SHIELD);
                        emit("shield");
                    } else if (ground != Stage.MAIN && downTap) {
                        ground = null;
                        dropT = 12;
                        y -= .05;
                        enter(State.AIR);
                    } else if (i.y < -.5) {
                        if (S != State.CROUCH) enter(State.CROUCH);
                    } else if (ax > .25) {
                        face = Calc.sgn(i.x);
                        boolean run = ax > .75;
                        State st = run ? State.RUN : State.WALK;
                        if (S != st) {
                            enter(st);
                            if (run && S != State.WALK) emit("dashstart");
                        }
                        double tv = (run ? c.run : c.walk) * face;
                        vx += Calc.clamp(tv - vx, -.028, .028);
                        fric = 0;
                        walk += Math.abs(vx);
                        if (run && sf % 15 == 7) emit("stepfx");
                    } else if (S != State.IDLE) enter(State.IDLE);
                }
                break;
            case State.SQUAT:
                if (buf[Input.SPECIAL] > 0 && i.y > .5 && special()) buf[Input.SPECIAL] = 0;
                else if (!hopping && i.y > .5 && buf[Input.SMASH] > 0) {
                    buf[Input.SMASH] = 0;
                    start("usmash");
                } else if (!hopping && i.y > .5 && buf[Input.ATTACK] > 0) {
                    buf[Input.ATTACK] = 0;
                    start("utilt");
                } else if (sf >= 4) {
                    boolean held = i.k[Input.JUMP] || (i.tapJump && i.y > .6);
                    ground = null;
                    vy = hopping ? hopSpeed() : held ? c.jump : c.jump * .7;
                    if (hopping) vx *= .5;
                    vx = Calc.clamp(vx, -c.airs * 1.15, c.airs * 1.15);
                    enter(State.AIR);
                    emit("jump");
                }
                break;
            case State.AIR:
                ctl = true;
                if (!tether() && !airAct()) tryFloat();
                break;
            case State.HELPLESS:
                ctl = true;
                if (!tether()) tryFloat();
                break;
            case State.TETHER:
                grav = false;
                tetherStep();
                break;
            case State.FLOAT:
                grav = false;
                floatT--;
                vy = Math.abs(vy) < .002 ? 0 : vy * .8;
                vx += Calc.clamp(i.x * FloatV - vx, -.008, .008);
                if ((limp || !airAct()) && (jumpHeld == 0 || floatT <= 0)) {
                    enter(limp ? State.HELPLESS : State.AIR);
                    emit("floatend");
                }
                break;
            case State.LAND:
                fric = .014;
                if (sf >= lag) {
                    enter(State.IDLE);
                    groundAct();
                }
                break;
            case State.SHIELD:
                shield -= .13;
                if (shield <= 0) shieldBreak();
                else if (buf[Input.JUMP] > 0) {
                    buf[Input.JUMP] = 0;
                    enter(State.SQUAT);
                    hopping = false;
                } else if (hopT > 0) {
                    hop();
                } else if (buf[Input.GRAB] > 0 || buf[Input.ATTACK] > 0) {
                    buf[Input.GRAB] = buf[Input.ATTACK] = 0;
                    enter(State.GRAB);
                    emit("grabtry");
                } else if (sideTap > 0 && Math.abs(i.x) > .6) startStep();
                else if (i.y < -.6 && downTap) {
                    if (ground != Stage.MAIN) {
                        ground = null;
                        dropT = 12;
                        y -= .05;
                        enter(State.AIR);
                    } else {
                        enter(State.SPOT);
                        emit("dodge");
                    }
                } else if (!i.k[Input.SHIELD] && sf > 6) enter(State.IDLE);
                break;
            case State.SHSTUN:
                fric = .01;
                if (--stun <= 0) {
                    enter(i.k[Input.SHIELD] ? State.SHIELD : State.IDLE);
                    sf = 5;
                }
                break;
            case State.ROLL:
                vx = sf < 20 ? rollDir * .19 : vx * .7;
                fric = 0;
                if (sf >= 29) {
                    face = -rollDir;
                    vx = 0;
                    enter(State.IDLE);
                }
                break;
            case State.STEP:
                if (stepN >= StepRule.MAX || (stepN >= StepRule.MIN && i.x * rollDir < .4))
                    stepEnd = true;
                fric = 0;
                vx = stepEnd ? 0 : rollDir * StepRule.V;
                if (!stepEnd) stepN++;
                else if (sf > stepN + StepRule.REC) {
                    enter(State.IDLE);
                    groundAct();
                }
                break;
            case State.SPOT:
                if (sf >= 25) enter(State.IDLE);
                break;
            case State.AIRDODGE:
                grav = sf > 12;
                if (sf < 14) {
                    vx *= .95;
                    if (!grav) vy *= .92;
                }
                if (sf >= 32) enter(State.AIR);
                break;
            case State.HIT:
                fric = .006;
                drift(i);
                if (--stun <= 0) {
                    enter(ground != null ? State.IDLE : State.AIR);
                    tumble = false;
                }
                break;
            case State.DOWN:
                {
                    boolean any =
                            i.x != 0
                                    || i.y != 0
                                    || buf[Input.JUMP] > 0
                                    || buf[Input.ATTACK] > 0
                                    || strongT > 0
                                    || hopT > 0
                                    || buf[Input.SHIELD] > 0;
                    if (sf > 22 && (any || sf > 70)) {
                        if (Math.abs(i.x) > .5) {
                            rollDir = Calc.sgn(i.x);
                            enter(State.ROLL);
                        } else {
                            enter(State.GETUP);
                            inv = 20;
                        }
                    }
                    break;
                }
            case State.GETUP:
            case State.TECH:
                if (sf >= 24) enter(State.IDLE);
                break;
            case State.BREAK:
                if (ground != null) stun -= pressedAny(i, old) ? 8 : 1;
                if (stun <= 0) enter(State.IDLE);
                break;
            case State.LEDGE:
                ledgeStep(i);
                grav = false;
                break;
            case State.CLIMB:
                {
                    grav = false;
                    int e = ledgeSide;
                    double t = Math.min(1, sf / 14.0);
                    y = -1.75 + 1.75 * Math.min(1, t * 1.4);
                    x = e * (Stage.HALF + .35 - t * 1.4);
                    vx = vy = 0;
                    if (sf >= 15) {
                        ground = Stage.MAIN;
                        y = 0;
                        if (climbAtk) start("ftilt");
                        else enter(State.IDLE);
                    }
                    break;
                }
            case State.GRAB:
                if (sf >= 7 && sf <= 9) tryGrab();
                if (state == State.GRAB && sf >= 32) enter(State.IDLE);
                break;
            case State.HOLD:
                {
                    var v = victim;
                    vx = 0;
                    if (v == null || v.state != State.HELD) enter(State.IDLE);
                    else {
                        v.mash += pressedAny(v.inp, v.old) ? 6 : 1;
                        char d = '\0';
                        if (sf > 8) {
                            if (strongT > 0) {
                                d = strongY > 0 ? 'u' : strongY < 0 ? 'd'
                                        : strongX * face > 0 ? 'f' : 'b';
                                strongT = 0;
                            } else if (i.y > .6) d = 'u';
                            else if (i.y < -.6) d = 'd';
                            else if (i.x * face > .5) d = 'f';
                            else if (i.x * face < -.5) d = 'b';
                            else if (buf[Input.ATTACK] > 0 || buf[Input.GRAB] > 0) d = 'f';
                        }
                        if (d != '\0') {
                            throwDir = d;
                            buf[Input.ATTACK] = buf[Input.GRAB] = 0;
                            enter(State.THROW);
                        } else if (v.mash > 70 + v.dmg * .4) {
                            v.enter(State.AIR);
                            v.vy = .18;
                            v.vx = face * .1;
                            v.ground = null;
                            enter(State.IDLE);
                            vx = -face * .08;
                        }
                    }
                    break;
                }
            case State.THROW:
                {
                    var v = victim;
                    vx = 0;
                    if (v != null && v.state == State.HELD && sf == 12) {
                        Blow th =
                                throwDir == 'f'
                                        ? new Blow().d(8).ang(42).bkb(62).kbg(58)
                                        : throwDir == 'b'
                                                ? new Blow().d(10).ang(138).bkb(52).kbg(74)
                                                : throwDir == 'u'
                                                        ? new Blow().d(7).ang(88).bkb(66).kbg(62)
                                                        : new Blow().d(6).ang(72).bkb(62).kbg(34);
                        boolean slams = slams();
                        if (slams) th = new Blow().d(6).ang(-102).bkb(92).kbg(0);
                        v.enter(State.HIT);
                        game.hurt(this, v, th, new Pt(v.x, v.y + 1.2), face, 1, true);
                        if (slams) {
                            v.slam = this;
                            if (ground != null) // 崖際でも、必ず床へ叩きつける
                                v.x = Calc.clamp(v.x, ground.x - ground.w, ground.x + ground.w);
                        }
                        if (throwDir == 'b') face *= -1;
                        victim = null;
                    }
                    if (sf >= 30) enter(State.IDLE);
                    break;
                }
            case State.HELD:
                grav = false;
                break;
            case State.RESPAWN:
                grav = false;
                vx = vy = 0;
                y = Math.max(6.9, y - .06);
                inv = 2;
                if (sf > 40 && (sf > 240 || i.x != 0 || i.y != 0 || Calc.any(i.k)
                        || i.hop || i.tx != 0 || i.ty != 0)) {
                    enter(State.AIR);
                    inv = 100;
                }
                break;
            case State.ATTACK:
                attackStep(i);
                break;
        }
        physics(i);
    }

    void attackStep(Input i) {
        if (amend(i)) return;
        var m = move;
        grav = true;
        fric = m.slide != 0 ? 0 : .012;
        ctl = ground == null;
        if (m.slide != 0) vx *= m.slide;
        boolean ch = m.chargeMax > 0;
        if (ch
                && sf == m.chargeF + 1
                && (charge < m.chargeMax || m.keep)
                && (m.special ? i.k[Input.SPECIAL] : (i.k[Input.SMASH] || i.k[Input.ATTACK]))) {
            sf = m.chargeF;
            if (charge < m.chargeMax) {
                charge++;
                if (charge % 8 == 1) emit("charge");
                if (m.keep && charge == m.chargeMax) emit("full");
            }
        }
        int s = sf;
        if (m.inv != null && s >= m.inv[0] && s <= m.inv[1]) inv = Math.max(inv, 2);
        if (m.turn > 0 && s <= m.turn && Math.abs(i.x) > .3) face = Calc.sgn(i.x);
        if (m.aim != null) aim(m, i, s);
        if (m.leap != null) leap(m, i, s);
        if (m.loop != null && s == m.loop[1] && charge < m.loop[2] && i.k[Input.SPECIAL]) {
            charge++;
            hitIds = 0;
            s = sf = m.loop[0];
        }
        if (m.vel != null && s == m.vel[0] && !(ch && charge > 0 && s == m.chargeF)) {
            if (m.velSteer) {
                ground = null;
                ky = 0;
                if (Math.abs(i.x) > .3) face = Calc.sgn(i.x);
                vx = i.x * .13 * m.reach;
                vy = m.vel[2];
            } else {
                if (!Double.isNaN(m.vel[1]) && ground != null) vx = m.vel[1] * face;
                if (!Double.isNaN(m.vel[2]) && ground == null) vy = m.vel[2];
            }
        }
        if (m.charging != null) {
            double a = m.charging[0], b = m.charging[1], v = m.charging[2];
            if (s < a && ground == null) {
                vx *= .9;
                vy *= .8;
                grav = false;
            }
            if (s >= a && s <= b) {
                vx = v * face;
                vy = m.rush > 0 && ground == null ? i.y * m.rush : 0;
                kx = ky = 0;
                grav = false;
                fric = 0;
                ctl = false;
                if (s % 2 != 0) emit("chargefx");
            }
            if (m.rush > 0
                    && s >= a
                    && s <= b) { // 突進: 足場の縁では、本舞台なら踏みとどまり、浮いた足場なら空中へ駆け出す。逆へ倒すと早めに止まる
                boolean edge = ground != null && (x - ground.x) * face > ground.w - .05;
                if (edge && ground != Stage.MAIN) ground = null;
                if (edge && ground != null || s > a + 14 && i.x * face < -.5) {
                    sf = (int) b;
                    vx = edge ? 0 : vx * .6;
                }
            }
            if (s > b) fric = .02;
        }
        if (m.blinkMode != null) {
            int a = m.blinkA, b = m.blinkB;
            double v = m.blinkV;
            if (s < a && ground == null) {
                vx *= .85;
                vy *= .8;
                grav = false;
            }
            if (s == a) {
                double dx = face, dy = 0;
                if ("dir".equals(m.blinkMode)) {
                    dx = i.x;
                    dy = i.y;
                    double l = Calc.hypot(dx, dy);
                    if (l < .3) {
                        dx = 0;
                        dy = 1;
                    } else {
                        dx /= l;
                        dy /= l;
                    }
                    if (Math.abs(dx) > .3) face = Calc.sgn(dx);
                    if (ground != null && dy <= .05) dy = .05;
                    ground = null;
                }
                bdx = dx;
                bdy = dy;
                kx = ky = 0;
                emit("blink");
            }
            if (s >= a && s <= b) {
                vx = bdx * v;
                vy = bdy * v;
                grav = false;
                fric = 0;
                ctl = false;
            }
            if (s == b + 1) {
                vx *= .12;
                vy *= .15;
                emit("blinkout");
            }
        }
        if (m.spawnKind != null && s == m.spawnF && !fired) {
            fired = true;
            game.spawn(this, m.spawnKind);
        }
        if (chr == 5 && glide(m, i, s)) return;
        if (m.soft > 0 && ground == null && vy < -m.soft) vy = -m.soft;
        if (m.swap > 0 && s == m.swap && !fired) { // 同じコマから、次の武器の同じ技へ乗り換える
            fired = true;
            rotate();
            m = move = kit().get(m.id);
        }
        if (m.chain != null
                && s >= m.from
                && (buf[Input.SPECIAL] > 0 || buf[Input.ATTACK] > 0)) {
            buf[Input.SPECIAL] = buf[Input.ATTACK] = 0;
            start(m.chain);
            return;
        }
        if (m.next != null && s >= m.from && buf[Input.ATTACK] > 0 && i.y == 0) {
            buf[Input.ATTACK] = 0;
            start(m.next);
            return;
        }
        if (s >= m.dur) {
            if (m.last) rotate();
            if (m.up && ground == null) enter(State.HELPLESS);
            else {
                release();
                if (ground != null) groundAct();
            }
        }
    }

    /* 糸渡り: 横必殺の糸を張ったあとも押し続けていると、糸の終端まで無敵で滑る。離すとそこで止まる。空中へ出たら、着地か崖つかまりまで次は使えない */
    public static final int GlideF = 15;
    public static final double GlideV = .85;

    boolean glide(Move m, Input i, int s) {
        if ("sspecial".equals(m.id) && s == GlideF && fired && i.k[Input.SPECIAL] && !glided) {
            start("glide");
            glideT = 0;
            emit("glide");
            m = move;
            s = 0;
        }
        if (!"glide".equals(m.id) || s > 2) return false;
        double r = (glideX - x) * face;
        grav = ctl = false;
        fric = 0;
        kx = ky = vy = 0;
        if (i.k[Input.SPECIAL] && r > .02 && glideT++ < 24) {
            vx = face * Math.min(GlideV, r);
            inv = Math.max(inv, 2);
            sf = 1;
            if (ground != null && Math.abs(x + vx - ground.x) > ground.w) ground = null;
            if (ground == null) {
                vy = Calc.clamp(glideY - y, -.2, .2);
                glided = true;
            }
        } else {
            sf = 3;
            vx = r > .02 ? face * .1 : 0;
        }
        return true;
    }

    /* 倒した向きへまっすぐ飛ぶ。aimA は真上からの角度で、横へは水平の10度上まで。飛び出してからもしばらく曲げられる。真上へは重力どおりの上昇 */
    void aim(Move m, Input i, int s) {
        double[] q = m.aim;
        if (s < q[0]) return;
        if (s > q[2]) {
            if (Math.abs(vx) > c.airs) vx *= .88;
            return;
        }
        if (s == q[0]) {
            ground = null;
            ky = 0;
            aimA = 0;
            aimV = q[3];
        }
        if (s <= q[1] && Calc.hypot(i.x, i.y) > .35 && (i.y > 0 || Math.abs(i.x) > .3)) {
            double t = Math.atan2(i.x, Math.max(i.y, 0)) / Calc.DEG, d = s == q[0] ? 180 : q[4];
            double most = q.length > 5 ? q[5] : 80;
            aimA += Calc.clamp(Calc.clamp(t, -most, most) - aimA, -d, d);
        }
        double sn = Math.sin(aimA * Calc.DEG), cs = Math.cos(aimA * Calc.DEG);
        if (Math.abs(sn) > .3) face = Calc.sgn(sn);
        aimV -= c.grav * cs + .004 * Math.abs(sn);
        vx = aimV * sn;
        vy = aimV * cs;
        grav = false;
        ctl = false;
    }

    /* 織女だけ: 空中でつかみを押すと、体の中心から崖の角までが足場の幅の1/8以内なら、糸をかけて引き寄せる。届かなければ何も起きない */
    public static final double TetherLen = Stage.HALF * 2 / 8;
    public static final int TetherT = 6;

    public boolean canTether() {
        return chr == 5
                && ground == null
                && ledgeCd == 0
                && ledgeN < 5
                && Math.abs(x) > Stage.HALF
                && Calc.hypot(Math.abs(x) - Stage.HALF, y + 1.2) <= TetherLen;
    }

    boolean tether() {
        if (chr != 5 || buf[Input.GRAB] == 0 || !canTether()) return false;
        buf[Input.GRAB] = 0;
        ledgeSide = Calc.sgn(x);
        face = -ledgeSide;
        vx = vy = kx = ky = 0;
        ff = false;
        flip = 0;
        enter(State.TETHER);
        emit("tether");
        return true;
    }

    void tetherStep() {
        vx = vy = kx = ky = 0;
        if (sf < TetherT) return;
        double tx = ledgeSide * (Stage.HALF + .35),
                dx = tx - x,
                dy = -1.75 - y,
                l = Calc.hypot(dx, dy),
                v = .22 + (sf - TetherT) * .06;
        if (l <= v) hang(ledgeSide);
        else {
            x += dx / l * v;
            y += dy / l * v;
        }
    }

    void ledgeStep(Input i) {
        int e = ledgeSide;
        x = e * (Stage.HALF + .35);
        y = -1.75;
        vx = vy = kx = ky = 0;
        face = -e;
        if (sf < 9) return;
        if (buf[Input.JUMP] > 0 || hopT > 0) {
            buf[Input.JUMP] = hopT = 0;
            ledgeCd = 26;
            enter(State.AIR);
            vy = c.jump * 1.02;
            vx = -e * .07;
            emit("jump");
        } else if (strongT > 0 || buf[Input.ATTACK] > 0 || buf[Input.SMASH] > 0) {
            strongT = buf[Input.ATTACK] = buf[Input.SMASH] = 0;
            ledgeCd = 26;
            enter(State.CLIMB);
            climbAtk = true;
            inv = Math.max(inv, 14);
        } else if (i.y > .5 || i.x * e < -.5 || i.k[Input.SHIELD]) {
            ledgeCd = 26;
            enter(State.CLIMB);
            climbAtk = false;
            inv = Math.max(inv, 22);
        } else if (i.y < -.5 || i.x * e > .5 || sf > 300) {
            enter(State.AIR);
            vy = -.02;
            vx = e * .04;
            ledgeCd = 34;
        }
    }

    /* 吹っ飛んでいる間の入力。飛ぶ速さの 7.5% だけ、倒した向きへずれる */
    static final double DriftK = .075;

    void drift(Input i) {
        double l = Calc.hypot(i.x, i.y), k = Calc.hypot(kx, ky) * DriftK;
        if (l < .3 || ground != null) return;
        l = Math.max(1, l);
        x += i.x / l * k;
        y += i.y / l * k;
    }

    /* 天蹄: 地上では低く跳び、空中ではゆっくり昇って一瞬止まる。そのあと勢いよく落ち、足場に着くと衝撃波になる（Land） */
    void leap(Move m, Input i, int s) {
        final int A = 12, Slam = 42;
        if (s < A) {
            if (ground == null) {
                vx *= .9;
                vy *= .7;
                grav = false;
            }
            return;
        }
        if (s == A) {
            leapAir = ground == null;
            ground = null;
            kx = ky = 0;
            emit("leap");
        }
        int t = s - A, n = leapAir ? 22 : 14;
        double h = m.leap[leapAir ? 1 : 0], v = leapAir ? .1 : .03;
        grav = ctl = false;
        vx += Calc.clamp(i.x * v - vx, -.012, .012);
        if (t < n) vy = 2 * h / n * (1 - (t + .5) / n);
        else if (s < Slam) {
            vy = 0;
            if (!leapAir) sf = Slam - 1;
        } else {
            vy = Math.max(-.52, vy - .07);
            if (s > 58) sf = 58;
        }
    }

    void physics(Input i) {
        State S = state;
        if (S == State.LEDGE
                || S == State.CLIMB
                || S == State.HELD
                || S == State.RESPAWN
                || S == State.DEAD
                || S == State.TETHER) return;
        if (ground != null) {
            if (fric != 0) vx -= Calc.clamp(vx, -fric, fric);
            vy = 0;
        } else {
            if (grav) {
                double maxF = ff ? c.fast : c.fall;
                if (vy > -maxF) vy = Math.max(-maxF, vy - c.grav);
                if (ctl && downTap && vy < .06 && !ff && S != State.ATTACK) {
                    ff = true;
                    vy = -c.fast;
                }
            }
            if (ctl) {
                double t = i.x * c.airs * (S == State.ATTACK ? move.reach : 1),
                        a = S == State.HELPLESS ? c.aira * .75 : c.aira;
                if (Math.abs(i.x) > .2) vx += Calc.clamp(t - vx, -a, a);
                else vx -= Calc.clamp(vx, -.0025, .0025);
            }
        }
        double k = Calc.hypot(kx, ky);
        if (k > 0) {
            double n = Math.max(0, k - (ground != null ? Duel.DECAY * 1.7 : Duel.DECAY));
            kx *= n / k;
            ky *= n / k;
            if (ground != null) ky = 0;
        }
        x += vx + kx;
        y += vy + ky;
        if (slam != null && S == State.HIT && y <= slam.y) {
            rebound();
            return;
        }
        double H = Stage.HALF, tvy = vy + ky;
        if (ground != null) {
            var p = ground;
            y = p.y;
            if (Math.abs(x - p.x) > p.w) {
                boolean slip =
                        (S == State.RUN
                                        || S == State.WALK
                                        || S == State.IDLE
                                        || S == State.HIT
                                        || S == State.LAND)
                                && !(S == State.IDLE && Math.abs(vx) < .03 && kx == 0);
                if (slip) {
                    ground = null;
                    if (S != State.HIT) enter(State.AIR);
                } else {
                    x = p.x + Calc.sgn(x - p.x) * p.w;
                    vx = 0;
                    kx = 0;
                }
            }
            return;
        }
        if (tvy <= 0) { // 着地
            if (py >= -.001 && y <= 0 && Math.abs(x) <= H) {
                land(0, Stage.MAIN);
                return;
            }
            if (dropT == 0 && !(i.y < -.6 && (state == State.AIR || state == State.HELPLESS)))
                for (var p : Stage.PLATS)
                    if (py >= p.y - .001 && y <= p.y && Math.abs(x - p.x) <= p.w) {
                        land(p.y, p);
                        return;
                    }
        }
        if (y < -.001 && Math.abs(x) < H + .32 && y + 2.1 > -Stage.THICK) { // 側面・底面
            if (py + 2.1 <= -Stage.THICK + .02) {
                y = -Stage.THICK - 2.1;
                if (vy > 0) vy = 0;
                if (ky > 0) ky *= -.5;
            } else if (y > -.35 && tvy > -.02 && Math.abs(x) < H) {
                if (tvy <= 0) land(0, Stage.MAIN);
            } else {
                x = Calc.sgn(x) * (H + .32);
                if (kx * -Calc.sgn(x) > .25) kx *= -.6;
                else kx = 0;
                if (vx * x < 0) vx = 0;
            }
        }
        int e = Calc.sgn(x);
        boolean up = state == State.ATTACK && move.up && sf > 14; // 崖つかまり
        if (ledgeCd == 0
                && (state == State.AIR
                        || state == State.HELPLESS
                        || state == State.FLOAT
                        || state == State.AIRDODGE
                        || up
                        || (state == State.ATTACK && move.once && sf > 24))
                && ledgeN < 5
                && !(i.y < -.5)
                && Math.abs(x) > H
                && Math.abs(x) < H + 1.15
                && y > -2.7
                && y < -.35
                && (tvy < .12 || up)) {
            hang(e);
        }
    }

    /** 双直剣の下投げか。 */
    private boolean slams() {
        return throwDir == 'd' && chr == FighterType.ATTENDANT && arm == FighterType.Arm.TWIN;
    }

    /** 叩きつけられて跳ね返る高さと、跳ねてから動けるようになるまでのコマ数。 */
    private static final double REBOUND = 2.1;
    private static final int REBOUND_STUN = 18;

    /** 床で跳ね返り、投げた側の真上へ来る。ダメージや入力では変わらない。 */
    private void rebound() {
        y = slam.y;
        kx = ky = 0;
        vy = Math.sqrt(2 * c.grav * REBOUND);
        vx = (slam.x - x) / (vy / c.grav);
        stun = REBOUND_STUN;
        ground = null;
        slam = null;
        emit("bounce");
    }

    void hang(int e) {
        double H = Stage.HALF;
        var o = game.other(this);
        if (o.state == State.LEDGE && o.ledgeSide == e && o.sf > 4) {
            o.enter(State.AIR);
            o.ledgeCd = 30;
            o.vx = e * .1;
            o.vy = .1;
        }
        ledgeSide = e;
        ledgeN++;
        enter(State.LEDGE);
        inv = ledgeN == 1 ? 36 : 4;
        jumps = 1;
        floatT = c.hover;
        sideUsed = glided = false;
        dodgeUsed = false;
        ff = false;
        flip = 0;
        emit("ledge");
        x = e * (H + .35);
        y = -1.75;
    }

    void land(double ny, Plat g) {
        y = ny;
        if (state == State.HIT && tumble) {
            if (techT > 0) {
                kx = ky = vx = vy = 0;
                ground = g;
                tumble = false;
                inv = 20;
                enter(State.TECH);
                emit("tech");
                return;
            }
            if (Calc.hypot(kx, ky + vy) > .42) {
                ky = Math.abs(ky + vy) * .65;
                vy = 0;
                emit("bounce");
                return;
            }
            ground = g;
            kx *= .4;
            ky = 0;
            vy = 0;
            tumble = false;
            enter(State.DOWN);
            emit("downed");
        } else {
            var m = move;
            ground = g;
            vy = 0;
            ky = 0;
            switch (state) {
                case State.ATTACK:
                    if (m.leap != null) {
                        if (sf >= 42) start("quake");
                    } else if (m.air) {
                        lag = sf > m.dur - 6 ? 4 : m.land;
                        enter(State.LAND);
                    } else if (m.up && sf > 28) {
                        lag = 16;
                        enter(State.LAND);
                    }
                    break; // 必殺技は続行
                case State.HELPLESS:
                    lag = 18;
                    enter(State.LAND);
                    break;
                case State.FLOAT:
                    lag = limp ? 18 : 3;
                    enter(State.LAND);
                    break;
                case State.AIRDODGE:
                    lag = 10;
                    enter(State.LAND);
                    break;
                case State.HIT:
                case State.BREAK:
                    break;
                default:
                    lag = ff ? 5 : 3;
                    enter(State.LAND);
                    break;
            }
            emit("land");
        }
        jumps = 1;
        floatT = c.hover;
        sideUsed = glided = false;
        dodgeUsed = false;
        ff = false;
        ledgeN = 0;
        flip = 0;
    }

    void tryGrab() {
        var v = game.other(this);
        double dx = (v.x - x) * face;
        double[] sp = v.span(x, face);
        double lo = sp[0], hi = sp[1];
        State s = v.state;
        if (hi > -.2
                && lo < 1.65 + c.fwd
                && Math.abs(v.y - y) < 1.1
                && v.inv == 0
                && !v.dodging()
                && !(s == State.DEAD
                        || s == State.HELD
                        || s == State.HOLD
                        || s == State.THROW
                        || s == State.LEDGE
                        || s == State.CLIMB
                        || s == State.DOWN
                        || s == State.RESPAWN
                        || s == State.BREAK)) {
            victim = v;
            v.enter(State.HELD);
            v.mash = 0;
            v.face = -face;
            v.vx = v.vy = v.kx = v.ky = 0;
            v.ground = null;
            enter(State.HOLD);
            var e = emit("grab");
            e.x = v.x;
            e.y = v.y + 1.3;
        }
    }

    /* 体が占める前後の範囲を、ox から f の向きに見た距離で返す。人の体なら1点 */
    /** {近い端, 遠い端} を返す。 */
    public double[] span(double ox, int f) {
        double lo = (x - ox) * f;
        if (c.fwd == 0) return new double[] {lo, lo};
        double a = lo + face * f * c.fwd, b = lo - face * f * 1.05;
        return new double[] {Math.min(a, b), Math.max(a, b)};
    }

    public boolean dodging() {
        return inv > 0
                || (state == State.STEP && sf < StepRule.INV)
                || (state == State.ROLL && sf >= 3 && sf <= 17)
                || (state == State.SPOT && sf >= 2 && sf <= 17)
                || (state == State.AIRDODGE && sf >= 2 && sf <= 24);
    }

    public void holdVictim() {
        var v = victim;
        if (v == null || v.state != State.HELD) return;
        double hx = 1.15, hy = .15;
        if (state == State.THROW) {
            double t = Math.min(1, sf / 12.0);
            char d = throwDir;
            if (d == 'b') {
                hx = .95 * Math.cos(t * Math.PI);
                hy = .15 + Math.sin(t * Math.PI) * .9;
            } else if (d == 'u') {
                hx = .95 - t * .6;
                hy = .15 + t * 1.2;
            } else if (slams()) { // 高く持ち上げてから叩きつける
                hx = 1.15 - t * .3;
                hy = .15 + Math.sin(t * Math.PI / 2) * 1.7;
            } else if (d == 'd') hy = .15 + Math.sin(t * Math.PI) * 1.3;
            else hx = .95 - Math.sin(t * Math.PI) * .4;
        }
        double wide = c.fwd + v.c.fwd;
        hx +=
                state == State.THROW && throwDir == 'b'
                        ? wide * Math.cos(Math.min(1, sf / 12.0) * Math.PI)
                        : wide;
        v.px = v.x;
        v.py = v.y;
        v.x = x + face * hx;
        v.y = y + hy;
    }

    public void shieldBreak() {
        shield = 25;
        enter(State.BREAK);
        stun = 210;
        ground = null;
        vy = .3;
        emit("break");
    }

    void launch() {
        var p = pend;
        pend = null;
        double a = p.ang, l = Calc.hypot(inp.x, inp.y);
        if (l > .4) { // ふっとび方向のずらし
            double ia = Math.atan2(inp.y, inp.x),
                    la = Math.atan2(Math.sin(a * Calc.DEG), Math.cos(a * Calc.DEG) * p.dir);
            a = la + Math.sin(ia - la) * 13 * Calc.DEG;
            kx = Math.cos(a) * p.v;
            ky = Math.sin(a) * p.v;
        } else {
            kx = Math.cos(a * Calc.DEG) * p.v * p.dir;
            ky = Math.sin(a * Calc.DEG) * p.v;
        }
        vx = vy = 0;
        ff = false;
        if (ground != null) {
            if (ky > .035) {
                ground = null;
                y += .02;
            } else if (ky < -.1) {
                ky = -ky * .8;
                ground = null;
                y += .02;
            } else ky = 0;
        }
    }

    void respawn() {
        x = idx == 1 ? 1.6 : -1.6;
        y = 9;
        vx = vy = kx = ky = 0;
        dmg = 0;
        shield = 50;
        ground = null;
        jumps = 1;
        floatT = c.hover;
        arm = FighterType.Arm.TWIN;
        sideUsed = dodgeUsed = glided = false;
        linked = false;
        slam = null;
        ledgeN = 0;
        pend = null;
        stun = 0;
        tumble = false;
        ff = false;
        face = idx == 1 ? -1 : 1;
        hitlag = 0;
        px = x;
        py = y;
        enter(State.RESPAWN);
        emit("respawn");
    }
}
