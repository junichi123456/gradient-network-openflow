package jp.mcserver.core.arena;

/**
 * 綻びの織女の技。糸を張り、その上を星と月が走る。
 */
final class WeaverMoves extends MoveSyntax {
    private WeaverMoves() { }
    static Move[] weaver() { return new Move[] {
      M("jab", "一の針", 21, "next=jab2 from=10",
        new Key[] { K(3, "pit=1 rx=.5 ry=1.9 kx=.55 ky=1.75 tw=14"), K(6, "rx=1.75 ry=1.35 tw=-6 lean=5", "out"), K(10, ""), K(21, "B") },
        C(4, 7, 1.6, 1.35, .6, 3.5, 66, 14, 18)),
      M("jab2", "二の針", 23, "next=jab3 from=11",
        new Key[] { K(4, "pit=1 rx=.6 ry=1.9 kx=.5 ky=1.8 tw=-12"), K(7, "kx=1.85 ky=1.3 tw=8 lean=8", "out"), K(11, ""), K(23, "B") },
        C(5, 8, 1.7, 1.3, .6, 3.5, 66, 14, 18)),
      M("jab3", "返し縫い", 35, "",
        new Key[] { K(7, "pit=1 rx=.3 ry=2.3 kx=.35 ky=2.2 lean=-8 hx=-.05"), K(11, "rx=1.95 ry=1.1 kx=1.95 ky=1.45 lean=14 hx=.12", "out"), K(17, ""), K(35, "B") },
        C(9, 13, 1.8, 1.25, .75, 6, 42, 44, 82)),
      M("ftilt", "突き縫い", 30, "spawn=9,stitch",
        new Key[] { K(8, "pit=1 rx=.2 ry=2.1 kx=.25 ky=1.9 lean=-7 tw=16 hx=-.08"), K(12, "rx=2.4 ry=1.35 kx=2.3 ky=1.1 lean=17 tw=-4 hx=.2", "out"), K(17, ""), K(30, "B") },
        C(9, 13, 2.3, 1.25, .68, 10.5, 40, 38, 94), C(9, 13, 1.1, 1.3, .6, 10.5, 40, 38, 94)),
      M("utilt", "天蓋", 30, "",
        new Key[] { K(5, "pit=1 wz=1 rx=1.1 ry=1.1 kx=1.1 ky=1 jx=.7 jy=.8 qx=.7 qy=.7 hy=-.12"), K(11, "rx=.35 ry=3.35 kx=-.15 ky=3.35 jx=1 jy=2.8 qx=-.8 qy=2.8 hy=.06 lean=-8", "out"), K(16, ""), K(30, "B") },
        C(6, 14, .1, 2.85, 1.1, 9, 87, 40, 74)),
      M("dtilt", "裾縫い", 25, "",
        new Key[] { K(5, "pit=1 rx=.5 ry=.9 kx=.5 ky=.8 hy=-.4 lean=16"), K(9, "rx=2.35 ry=.12 kx=2.05 ky=.15 hy=-.45 lean=24 hx=.15", "out"), K(13, ""), K(25, "B") },
        C(6, 11, 2.1, .3, .62, 8, 74, 40, 46), C(6, 11, 1.1, .3, .5, 8, 74, 40, 46)),
      M("dash", "滑り針", 41, "slide=.982 dashMove=1",
        new Key[] { K(7, "pit=1 wz=1 rx=.4 ry=1.8 kx=.5 ky=1.6 jx=.3 jy=1 qx=.3 qy=1 lean=14"), K(12, "rx=2.1 ry=1.3 kx=2 ky=1 jx=1.7 jy=.7 qx=1.7 qy=1.6 lean=24 hx=.2", "out"), K(22, ""), K(41, "B") },
        C(8, 18, 1.5, 1.1, .9, 11, 54, 48, 64)),
      M("fsmash", "縫い留め", 52, "chargeF=15 chargeMax=60",
        new Key[] { K(15, "pit=1 wz=1 rx=-.1 ry=2.6 kx=0 ky=2.5 jx=-.3 jy=1.9 qx=-.3 qy=2 lean=-14 hx=-.22 tw=18"), K(20, "rx=2.75 ry=1.45 kx=2.75 ky=1.15 jx=2.5 jy=.75 qx=2.5 qy=1.85 lean=24 hx=.42 tw=-4", "out"), K(30, ""), K(52, "B") },
        C(18, 23, 2.6, 1.25, .85, 19, 38, 34, 98, "big=1"), C(18, 23, 1.2, 1.25, .7, 16, 38, 34, 92, "big=1")),
      M("usmash", "デイライト", 50, "chargeF=12 chargeMax=60 spawn=17,day",
        new Key[] { K(12, "pit=1 wz=1 rx=.9 ry=.5 kx=.9 ky=.5 jx=-.6 jy=.5 qx=-.6 qy=.5 hy=-.3"), K(17, "rx=.45 ry=3.7 kx=.05 ky=3.75 jx=1.15 jy=3.15 qx=-.95 qy=3.15 hy=.1", "out"), K(26, ""), K(50, "B") }), // 本体に当たり判定はなく、糸を走る星だけが当たる
      M("dsmash", "サンライト", 50, "chargeF=11 chargeMax=60 spawn=16,sun",
        new Key[] { K(11, "pit=1 wz=1 rx=.7 ry=2.5 kx=.5 ky=2.6 jx=-.8 jy=2.4 qx=-.8 qy=2.4 hy=.08"), K(15, "rx=2.3 ry=.15 kx=1.7 ky=.1 jx=-2.3 jy=.15 qx=-1.8 qy=.1 hy=-.22", "in"), K(26, ""), K(50, "B") },
        B(13, 18, -2.85, 2.85, -.3, 1.3, 15, 32, 38, 90, "both=1 big=1")),
      M("nair", "糸車", 41, "air=1 land=10 spawn=5,airN",
        new Key[] { K(5, "pit=1 wz=1 rx=1.3 ry=1.5 kx=1.2 ky=.8 jx=-1.2 jy=1.5 qx=-1.2 qy=.8 spin=-15"), K(20, "spin=360", "lin"), K(41, "pit=0 wz=0 spin=360") },
        C(5, 20, 0, 1.15, 1.35, 9, 48, 26, 66, "both=1")),
      M("fair", "前縫い", 39, "air=1 land=13 spawn=9,airF",
        new Key[] { K(8, "pit=1 rx=.2 ry=2.5 kx=.3 ky=2.3 lean=-10"), K(12, "rx=2.1 ry=1.15 kx=2 ky=.85 lean=20", "out"), K(18, ""), K(39, "B") },
        C(9, 14, 1.8, 1.15, .85, 12, 42, 30, 90)),
      M("bair", "後ろ縫い", 40, "air=1 land=13 spawn=9,airB",
        new Key[] { K(8, "wz=1 jx=-.6 jy=2 qx=-.6 qy=1.9 lean=10 tw=10"), K(12, "jx=-2.2 jy=1.4 qx=-2.15 qy=1.05 lean=22 hx=-.1", "out"), K(19, ""), K(40, "B") },
        C(9, 14, -1.9, 1.2, .82, 13.5, 140, 28, 90)),
      M("uair", "空縫い", 36, "air=1 land=10 spawn=7,airU",
        new Key[] { K(6, "pit=1 rx=.8 ry=1.6 kx=-.3 ky=1.6"), K(10, "rx=.35 ry=3.5 kx=-.1 ky=3.5 lean=-8", "out"), K(17, ""), K(36, "B") },
        C(7, 13, .1, 2.8, 1.0, 11, 84, 32, 88)),
      M("dair", "真下縫い", 48, "air=1 land=19 spawn=13,airD",
        new Key[] { K(12, "pit=1 wz=1 rx=.7 ry=1.7 kx=.5 ky=1.7 jx=.2 jy=1.8 qx=0 qy=1.8 hy=.12"), K(15, "rx=.4 ry=-.85 kx=.2 ky=-.95 jx=0 jy=-.7 qx=.1 qy=-.75 hy=.1", "in"), K(28, ""), K(48, "B") },
        C(13, 20, .2, -.4, .9, 13.5, -82, 24, 78, "big=1")),
      /* 必殺技 */
      M("nspecial", "スターライト", 34, "special=1 turn=10 chargeF=9 chargeMax=32 spawn=12,star",
        new Key[] { K(9, "pit=.7 rx=.9 ry=2.4 kx=.8 ky=2.2"), K(13, "pit=.7 rx=1.4 ry=1.9 kx=1.3 ky=1.7", "out"), K(20, ""), K(34, "B") }),
      M("sspecial", "トワイライト", 32, "special=1 spawn=10,twilight",
        new Key[] { K(8, "pit=1 rx=.4 ry=2 kx=.4 ky=1.8"), K(11, "rx=2.1 ry=1.75 kx=2.1 ky=1.05 lean=8", "out"), K(18, ""), K(32, "B") },
        C(9, 12, 1.6, 1.35, .7, 7, 48, 44, 44)),
      M("glide", "糸渡り", 20, "special=1", // 横必殺を押し続けたとき。滑っている間は2コマ目に留まる
        new Key[] { K(2, "pit=1 wz=1 rx=1.9 ry=1.5 kx=1.8 ky=1.1 jx=-1.1 jy=1 qx=-1.1 qy=1.5 lean=26 hy=.08"), K(7, "lean=6 hy=-.08", "out"), K(20, "B") }),
      M("uspecial", "ナイトライト", 54, "special=1 up=1 vel=12,steer,.43 spawn=11,night reach=.95",
        new Key[] { K(10, "pit=1 rx=.7 ry=2.2 kx=.5 ky=2.2 hy=-.12 wa=.3"), K(14, "rx=.25 ry=3.7 kx=.05 ky=3.8 hy=.1 wa=1 lean=-4", "out"), K(34, "ry=3.2 ky=3.3"), K(54, "pit=0") },
        C(12, 19, .15, 2.4, .95, 8, 80, 52, 52, "both=1")),
      M("dspecial", "スポットライト", 66, "special=1 bind=7,34", // 35コマ目からの32コマが不発の隙
        new Key[] { K(6, "wz=0 hy=-.06"), K(34, ""), K(42, "hy=-.1"), K(58, ""), K(66, "B") }),
      M("loose", "糸ほどき", 15, "special=1",
        new Key[] { K(1, "hy=-.06"), K(6, "pit=1 rx=1.2 ry=2 kx=1.2 ky=1.6", "out"), K(15, "B") }),
    }; }
}
