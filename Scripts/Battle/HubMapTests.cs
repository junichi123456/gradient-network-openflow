using System;
using System.Collections.Generic;
using System.Linq;
using System.Text.Json.Nodes;
using System.Threading.Tasks;
using Godot;
using MysteryDungeon.Combat;
using MysteryDungeon.Hub;
using MysteryDungeon.Species;
using MysteryDungeon.Story;

namespace MysteryDungeon.Battle;

// ハコニワ再設計（町の概略図の形の土地・広場の施設・ポイントと売買）のヘッドレス検証。BattleTestScene から呼ぶ。
public static class HubMapTests
{
    private sealed class Host : IStoryHost
    {
        public readonly List<string> Lines = new();
        public Task Say(SayLine l) { Lines.Add($"{l.DisplayName}:{l.Text}"); return Task.CompletedTask; }
        public Task Narration(string t) { Lines.Add("N:" + t); return Task.CompletedTask; }
        public Task<int> Choice(IReadOnlyList<string> o) => Task.FromResult(o.Count - 1);
        public Task<string> NameInput(string d, int m) => Task.FromResult("テスト名");
        public Task Fade(string m, double s) => Task.CompletedTask;
        public Task Wait(double s) => Task.CompletedTask;
    }

    private static HubUpgradeManager NewHub() => new();
    private static HashSet<string> Charts(params string[] ids) => ids.ToHashSet();
    private static string Ids(IEnumerable<HubFacilityDef> l) => string.Join(",", l.Select(f => f.Id));

    public static void Run()
    {
        void Check(string label, bool ok, string detail) => GD.Print($"[検証] {label}: {(ok ? "OK" : "NG")} ({detail})");
        var map = HubData.Map; var geo = new HubGeometry(map); var half = HubWorld.PlayerHalf;
        var errs = new List<string>();
        var db = StoryBootstrap.LoadFromRes(errs);

        // ---- (1) 町の概略図の形（歩行マスク・障害物・カメラ） ----
        float K = HubMapDef.Scale;
        var spawn = map.SpawnPos;
        Vector2 S(Vector2 p, Vector2 d) => geo.Slide(p, d, half);
        Vector2 W(float x, float y) => new Vector2(x, y) * K;
        Check("初期位置（十字路）は歩ける道の上で、区画は center",
              !geo.Blocked(spawn, half) && geo.MaskAt(spawn) == 255 && geo.AreaAt(spawn) == "center" && map.Version == 2 && K == 4 && map.Spawn[0] == 366 && map.Spawn[1] == 290,
              $"spawn={spawn} mask={geo.MaskAt(spawn)} area={geo.AreaAt(spawn)}");
        var imgBounds = new Rect2(0, 0, geo.MaskW * K, geo.MaskH * K);
        Check("歩行マスクは 740x610 で、土地は不規則な形（外接矩形の6割未満）。外の余白・北東の切れ込み・南の脇は歩けない",
              geo.MaskW == 740 && geo.MaskH == 610 && imgBounds.Encloses(geo.Bounds) && geo.Bounds.Size.X > 2000 && geo.Bounds.Size.Y > 1800
              && geo.MaskAt(W(10, 10)) == 0 && geo.MaskAt(W(480, 180)) == 0 && geo.MaskAt(W(600, 450)) == 0 && geo.MaskAt(W(150, 150)) == 0
              && geo.MaskAt(W(185, 440)) != 0 && geo.MaskAt(W(450, 500)) != 0 && geo.MaskAt(W(600, 250)) != 0 && geo.MaskAt(W(369, 75)) != 0,
              $"bounds={geo.Bounds}");
        // 壁（土地の外）で止まる: 各方向へ遠くまで歩こうとしても、土地の中に留まる。
        var dirs = new[] { new Vector2(0, -4000), new Vector2(0, 4000), new Vector2(-4000, 0), new Vector2(4000, 0) };
        int wallBad = 0; var ends = new List<Vector2>();
        foreach (var d in dirs)
        {
            var e = S(spawn, d); ends.Add(e);
            if (geo.Blocked(e, half) || !geo.Bounds.HasPoint(e) || e.DistanceTo(spawn + d) < 100) wallBad++;
        }
        var beyondS = S(W(460, 470), new Vector2(0, 2000));
        Check("壁: 十字路から上下左右へ歩き続けても土地の外に出ず、外へは進めない（止まった先の1px先は不可）",
              wallBad == 0 && geo.Blocked(beyondS + new Vector2(0, 4), half) && beyondS.Y < 2200 && ends[0].Y > 200,
              $"北{ends[0]} 南{ends[1]} 西{ends[2]} 東{ends[3]} 南端{beyondS}");
        // 障害物で止まる: 噴水・大木・ベンチ・畑・寝床の家。
        Vector2 Walk(float x, float y, float dx, float dy) => S(W(x, y), new Vector2(dx, dy));
        var fo = map.Obstacles.First(o => o.Id == "fountain"); var big = map.Obstacles.First(o => o.Id == "big_tree");
        var tFountain = Walk(130, 396, 1500, 0); 
        var tBench = Walk(165, 330, 0, 800); var tField = Walk(320, 120, 0, 800); var tBed = Walk(369, 130, 0, -800);
        var tTreeW = Walk(75, 352, 800, 0);
        bool stopFountain = tFountain.X + half.X <= (fo.Center[0] - fo.Radius) * K + 1 && !geo.Blocked(tFountain, half) && tFountain.X > 130 * K + 50;
        bool stopBench = tBench.Y + half.Y <= 350 * K + 1 && tBench.Y > 330 * K + 20;
        bool stopField = tField.Y + half.Y <= 145 * K + 1 && tField.Y > 120 * K + 20;
        bool stopBed = tBed.Y - half.Y >= (92 + 20) * K - 1 && tBed.Y < 130 * K - 20;
        bool stopTree = !geo.Blocked(tTreeW, half) && tTreeW.X + half.X <= (big.Center[0] - big.Radius) * K + 1 && tTreeW.X > 75 * K + 20;
        Check("障害物: 噴水・ベンチ・畑・寝床の家・大木に当たると止まる（めり込まない。進めた分は動いている）",
              stopFountain && stopBench && stopField && stopBed && stopTree,
              $"噴水{tFountain} ベンチ{tBench} 畑{tField} 寝床{tBed} 大木{tTreeW}");
        // 滑る: ベンチの上から斜めに押すと、当たった軸（下）だけ止まって、もう一方（右）は進む。
        var slideFrom = W(135, 405); var slid = S(slideFrom, new Vector2(40, 120));
        Check("障害物は斜めに押すと軸ごとに滑る（片方の軸だけ止まる）", !geo.Blocked(slid, half) && Math.Abs((slid - slideFrom).X - 40) < 0.01f && (slid - slideFrom).Y > 20 && (slid - slideFrom).Y < 119 && slid.Y + half.Y <= 421 * K + 1,
              $"{slideFrom}->{slid}");
        // カメラ・地面・障害物の見た目・Geometry を HubPlayer へ
        var rootN = new Node2D(); var pl = new HubPlayer(); rootN.AddChild(pl);
        HubWorld.BuildStatic(rootN, map, geo, pl);
        var cam = pl.GetNode<Camera2D>("Camera2D"); var gnd = rootN.GetNode<Sprite2D>("Ground"); var decor = rootN.GetNode<Node2D>("Decor");
        Check("カメラの可動域は土地の外接矩形、地面は1枚の画像を最近傍で4倍、障害物は全件に見た目があり、主人公に幾何が渡る。主人公の速度は300",
              cam.LimitLeft == (int)geo.Bounds.Position.X && cam.LimitTop == (int)geo.Bounds.Position.Y && cam.LimitRight == (int)geo.Bounds.End.X && cam.LimitBottom == (int)geo.Bounds.End.Y
              && gnd.Scale == new Vector2(4, 4) && gnd.Texture != null && gnd.Texture.GetWidth() == 740 && gnd.Texture.GetHeight() == 610 && gnd.TextureFilter == CanvasItem.TextureFilterEnum.Nearest
              && decor.GetChildCount() == map.Obstacles.Count && map.Obstacles.Count >= 12 && pl.Geometry == geo && pl.Speed == 300f
              && rootN.GetChildren().All(c => !c.Name.ToString().StartsWith("slot")),
              $"limit {cam.LimitLeft},{cam.LimitTop},{cam.LimitRight},{cam.LimitBottom} decor={decor.GetChildCount()}/{map.Obstacles.Count}");
        rootN.Free();
        // 地面の画像と歩行マスクの整合（地面が透明の所は歩けない、土地は歩ける）
        var gimg = HubData.LoadImage(map.Ground); gimg.Convert(Image.Format.Rgba8);
        int gMis = 0;
        for (int gy = 0; gy < geo.MaskH; gy += 3) for (int gx = 0; gx < geo.MaskW; gx += 3)
            if ((gimg.GetPixel(gx, gy).A > 0.5f) != (geo.MaskAt(new Vector2(gx + 0.5f, gy + 0.5f) * K) != 0)) gMis++;
        Check("hub_ground.png は歩行マスクと同じ形（土地=不透明、外=透明）", gMis == 0 && gimg.GetWidth() == geo.MaskW, $"不一致{gMis}");

        // ---- (1b) 配置: 土地の内側・重ならない・歩いて到達できる ----
        var geoF = new HubGeometry(map, includeFacilities: true);
        var flood = geoF.Flood(spawn, half);
        var targets = new List<(string, Vector2)>();
        foreach (var f in map.Fixtures.Where(f => f.Kind != "resident")) targets.Add((f.Id, f.Stand));
        foreach (var f in map.Facilities) targets.Add((f.Id, f.Front));
        foreach (var sl in map.Slots) targets.Add((sl.Id, sl.Front * K));
        targets.Add(("battle_return", new Vector2(map.Fixtures.First(f => f.Kind == "battle").ReturnPosition[0], map.Fixtures.First(f => f.Kind == "battle").ReturnPosition[1]) * K));
        var unreach = targets.Where(t => !geoF.Reaches(flood, spawn, t.Item2, half)).Select(t => t.Item1).ToList();
        Check("初期位置から、寝床・作業台・パルボックス・各施設の前・全スロットの前・噴水（対戦入口）・ダンジョンゲートのすべてに歩いて到達できる（マスク上の経路探索）",
              unreach.Count == 0 && flood.Count > 5000 && targets.Count >= 5 + 5 + map.Slots.Count && map.Facilities.Select(f => f.Id).Distinct().Count() == 5,
              unreach.Count == 0 ? $"{targets.Count}地点 格子{flood.Count}点" : "届かない: " + string.Join(",", unreach));

        bool InLand(Vector2 img) => geo.MaskAt(img * K) != 0;
        bool RectInLand(Rect2 r) => new[] { r.Position, new Vector2(r.End.X, r.Position.Y), new Vector2(r.Position.X, r.End.Y), r.End, r.GetCenter() }.All(InLand);
        var foots = new List<(string Id, Rect2 R)>();
        foreach (var f in map.Fixtures.Where(f => f.Block && f.Size != null)) foots.Add((f.Id, f.Footprint));
        foreach (var f in map.Facilities.Where(f => f.Id != "lab")) foots.Add((f.Id, f.Footprint));
        foreach (var sl in map.Slots) foots.Add((sl.Id, sl.Footprint));
        foreach (var o in map.Obstacles.Where(o => !o.IsCircle)) foots.Add((o.Id, o.Box));
        var circles = map.Obstacles.Where(o => o.IsCircle).ToList();
        var outside = foots.Where(f => !RectInLand(f.R)).Select(f => f.Id).Concat(circles.Where(c => !InLand(c.CenterPos) || !InLand(c.CenterPos + new Vector2(0, c.Radius))).Select(c => c.Id)).ToList();
        var overlap = new List<string>();
        for (int i = 0; i < foots.Count; i++)
            for (int j = i + 1; j < foots.Count; j++)
                if (foots[i].R.Intersects(foots[j].R)) overlap.Add($"{foots[i].Id}x{foots[j].Id}");
        foreach (var c in circles)
        {
            foreach (var f in foots)
            {
                var near = new Vector2(Math.Clamp(c.Center[0], f.R.Position.X, f.R.End.X), Math.Clamp(c.Center[1], f.R.Position.Y, f.R.End.Y));
                if (near.DistanceTo(c.CenterPos) < c.Radius) overlap.Add($"{c.Id}x{f.Id}");
            }
            foreach (var c2 in circles.Where(c2 => string.CompareOrdinal(c2.Id, c.Id) > 0))
                if (c.CenterPos.DistanceTo(c2.CenterPos) < c.Radius + c2.Radius) overlap.Add($"{c.Id}x{c2.Id}");
        }
        var points = new List<(string, Vector2)>();
        foreach (var f in map.Fixtures) points.Add((f.Id + ".stand", f.ImgStand)); 
        foreach (var f in map.Fixtures.Where(f => f.Kind == "resident")) points.Add((f.Id, f.ImgPos));
        foreach (var f in map.Facilities) { points.Add((f.Id + ".front", f.ImgFront)); foreach (var n in f.Npc) points.Add((f.Id + ".npc", f.ImgFront + new Vector2(n.Offset[0], n.Offset[1]) / K)); }
        foreach (var sl in map.Slots) points.Add((sl.Id + ".front", sl.Front));
        for (int i = 0; i < 16; i++) points.Add(("recruit" + i, map.RecruitPos(i) / K));
        var badPts = points.Where(p => !InLand(p.Item2) || geoF.InObstacle(p.Item2 * K, new Vector2(0.5f, 0.5f)) || foots.Any(f => f.R.HasPoint(p.Item2))).Select(p => p.Item1).ToList();
        Check("全施設・設備・スロット・障害物は土地の内側にあり、互いに重ならない（lab は clinic と同位置で置換）。立ち位置・NPC・勧誘仲間の席は建物や障害物の中にない",
              outside.Count == 0 && overlap.Count == 0 && badPts.Count == 0 && map.Slots.Count >= 10
              && map.Slots.Select(s2 => s2.Id).Distinct().Count() == map.Slots.Count && map.Slots.All(s2 => s2.Id.StartsWith("slot_") && "NESW".Contains(s2.Facing))
              && map.Facility("lab").Pos == map.Facility("clinic").Pos,
              $"外{string.Join(",", outside)} 重なり{string.Join(",", overlap)} 点{string.Join(",", badPts)}");

        // ---- (1c) 区画 ----
        var gate = map.Fixtures.First(f => f.Kind == "gate"); var bed = map.Fixtures.First(f => f.Id == "pal_bed"); var bat = map.Fixtures.First(f => f.Kind == "battle");
        Check("区画判定: 寝床前=north・十字路=center・噴水前=west・ダンジョンゲート=south。設備・施設の area と一致",
              geo.AreaAt(bed.Stand) == "north" && geo.AreaAt(spawn) == "center" && geo.AreaAt(bat.Stand) == "west" && geo.AreaAt(gate.Stand) == "south"
              && geo.AreaAt(W(-50, -50)) == "" && map.Areas.Select(a => a.Id).OrderBy(x => x).SequenceEqual(new[] { "center", "north", "south", "west" })
              && map.Fixtures.All(f => geo.AreaAt(f.Pos) == f.Area) && map.Facilities.All(f => geo.AreaAt(f.Pos) == f.Area),
              $"{geo.AreaAt(bed.Stand)}/{geo.AreaAt(spawn)}/{geo.AreaAt(bat.Stand)}/{geo.AreaAt(gate.Stand)}");
        var west = geo.AreaAt(W(60, 400)); var south = geo.AreaAt(W(450, 450)); var north = geo.AreaAt(W(300, 100)); var east = geo.AreaAt(W(650, 250));
        Check("区画判定: 西の公園=west・南の道=south・北の拠点=north・東の商店通り=center", west == "west" && south == "south" && north == "north" && east == "center", $"{west}/{south}/{north}/{east}");

        // ---- (2) 施設の出現 ----
        var steps = new (string[] Done, string Want)[]
        {
            (new string[0], ""), (new[] { "c01", "c02" }, ""),
            (new[] { "c01", "c02", "c03" }, "warehouse"),
            (new[] { "c01", "c02", "c03", "c04" }, "warehouse,bushigaeru_shop"),
            (new[] { "c01", "c02", "c03", "c04", "c05" }, "warehouse,bushigaeru_shop,bulferno_diner"),
            (new[] { "c01", "c02", "c03", "c04", "c05", "c06" }, "warehouse,bushigaeru_shop,bulferno_diner,clinic"),
            (new[] { "c01", "c02", "c03", "c04", "c05", "c06", "c07", "c08", "c09", "c10", "c11" }, "warehouse,bushigaeru_shop,bulferno_diner,clinic"),
            (new[] { "c01", "c02", "c03", "c04", "c05", "c06", "c07", "c08", "c09", "c10", "c11", "c12" }, "warehouse,bushigaeru_shop,bulferno_diner,lab"),
        };
        var appear = new List<string>();
        foreach (var (done, want) in steps)
        {
            var st = new StoryState(); foreach (var c in done) st.CompletedCharts.Add(c);
            var a = NewHub(); a.ImportState(new SaveData { Story = st });
            var b = NewHub(); var r = SaveService.Parse(SaveService.Serialize(a.ExportState())); b.ImportState(r.Data);
            string now = Ids(map.VisibleFacilities(a.Story.CompletedCharts)), after = Ids(map.VisibleFacilities(b.Story.CompletedCharts));
            if (now != want || after != want) appear.Add($"{done.Length}: '{now}'/'{after}' != '{want}'");
        }
        Check("施設の出現: 2完了まで無し → 3で倉庫 → 4・5・6で順に増え → 12で診療所が研究所に置換。セーブ・ロード後も同じ",
              appear.Count == 0, appear.FirstOrDefault() ?? "8段階OK");
        string chartBad = string.Join(",", map.Facilities.Where(f => !(db.Chart(f.AppearsAfter)?.HubChanges.Contains(f.Id) ?? false)).Select(f => f.Id));
        var c11 = db.Chart("c11"); var c03 = db.Chart("c03");
        Check("hub_map の施設は charts.json の hub_changes と一致（c03=倉庫・c06=診療所・c12=研究所、c03 の clinic と c11 の lab は無い）",
              chartBad == "" && !c03.HubChanges.Contains("clinic") && !c11.HubChanges.Contains("lab") && db.Chart("c12").HubChanges.Contains("lab")
              && map.Facilities.All(f => db.Character(f.Npc.FirstOrDefault()?.Id ?? "") != null && f.Greeting.Count is >= 1 and <= 3 && f.Greeting.All(g => db.Character(g.Who) != null)),
              chartBad == "" ? "一致" : chartBad);
        int nodeBad = 0;
        foreach (var f in map.Facilities)
        {
            var n = HubWorld.BuildPlazaFacility(f, null, null);
            if (n.GetNodeOrNull<StaticBody2D>("Building") == null || n.GetNodeOrNull<HubSpot>("Spot") == null || n.GetChildren().OfType<Node2D>().Count(x => x.Name.ToString().StartsWith("Npc_")) != f.Npc.Count) nodeBad++;
            n.Free();
        }
        Check("広場の施設ノード（建物・Enter地点・NPC）が全施設で組み立てられる", nodeBad == 0, $"不備{nodeBad}/{map.Facilities.Count}");

        // ---- (3) 倉庫 ----
        var hw = NewHub();
        hw.GrantItem("baked_berries", 2); hw.GrantItem("wood", 3); hw.GrantItem("fire_bow_arrow", 4);
        var d1 = hw.Deposit("baked_berries", 1); var d2 = hw.Deposit("wood", 1); var d3 = hw.Deposit("baked_berries", 5);
        bool dep = d1.Ok && !d2.Ok && !d3.Ok && hw.CarriedCount("baked_berries") == 1 && hw.StoredCount("baked_berries") == 1 && hw.MaterialBank["wood"] == 3;
        var w1 = hw.Withdraw("baked_berries", 1); var w2 = hw.Withdraw("baked_berries", 1);
        bool wd = w1.Ok && !w2.Ok && hw.CarriedCount("baked_berries") == 2 && hw.StoredCount("baked_berries") == 0;
        hw.Deposit("fire_bow_arrow", 4);
        var hw2 = NewHub(); hw2.ImportState(SaveService.Parse(SaveService.Serialize(hw.ExportState())).Data);
        Check("倉庫: 預け入れ・引き出しの往復と保存（素材は預けられない／持ち物の不足・倉庫の不足は拒否）",
              dep && wd && hw2.StoredCount("fire_bow_arrow") == 4 && hw2.CarriedCount("baked_berries") == 2, $"dep={dep} wd={wd} saved={hw2.StoredCount("fire_bow_arrow")}");
        var hf = NewHub(); hf.GrantItem("baked_berries", InventoryManagerCap());
        var sdata = new SaveData(); sdata.Hub.Storage["low_grade_medical_supplies"] = 1; sdata.Hub.Storage["wood"] = 0;
        var full = NewHub(); full.GrantItem("baked_berries", InventoryManagerCap()); full.ImportState(new SaveData { Hub = sdata.Hub, Inventory = full.ExportState().Inventory });
        var wf = full.Withdraw("low_grade_medical_supplies", 1);
        Check("倉庫: 持ち物の上限を超える引き出しは拒否し、理由を返す（倉庫は減らない）", !wf.Ok && wf.Message.Contains("いっぱい") && full.StoredCount("low_grade_medical_supplies") == 1, wf.Message);

        // ---- (4) 通貨 ----
        var rw = HubData.Rewards;
        int r3 = rw.ClearReward(db, db.Dungeon("d03_c3"), false), r5 = rw.ClearReward(db, db.Dungeon("d07_c5"), false);
        int rs = rw.ClearReward(db, db.Dungeon("d34_s34"), false), rx = rw.ClearReward(db, db.Dungeon("x36"), false);
        var defOk = db.Dungeons.FirstOrDefault(d => d.Boss is { DefeatOk: true });
        Check("クリア報酬 30+10×チャート番号（補完は挿入先・追加枠は最終チャート）、敗北は0",
              r3 == 60 && r5 == 80 && rs == 150 && rx == 230 && rw.ClearReward(db, db.Dungeon("d03_c3"), true) == 0 && defOk != null && rw.ClearReward(db, defOk, true) == 0,
              $"c3={r3} c5={r5} 補完12={rs} 追加={rx} defeat_ok={defOk?.Id}");
        var pay = NewHub(); pay.GrantItem("baked_berries", 2); pay.GrantItem("fire_bow_arrow", 1); pay.GrantItem("wood", 1);
        var s1 = pay.Sell("nonfood", "baked_berries", 1, rw); var s2 = pay.Sell("food", "fire_bow_arrow", 1, rw);
        var s3 = pay.Sell("food", "baked_berries", 2, rw); var s4 = pay.Sell("", "wood", 1, rw); var s5 = pay.Sell("nonfood", "fire_bow_arrow", 1, rw);
        Check("売却: 食品は飯店だけ・食品以外は物産だけ・素材は不可。売値は買値の半分（切り捨て）",
              !s1.Ok && !s2.Ok && s3.Ok && !s4.Ok && s5.Ok && pay.Points == 15 * 2 + 15 && ItemDatabase.Get("fire_bow_arrow").Price / 2 == 15, $"points={pay.Points}");
        var buy = NewHub(); buy.AddPoints(70);
        var b1 = buy.Buy("food", "baked_berries", 3); var b2 = buy.Buy("food", "baked_berries", 2); var b3 = buy.Buy("nonfood", "baked_berries", 1); var b4 = buy.Buy("", "wood", 1);
        Check("購入: 残高が足りなければ拒否（残高は減らない）、買えれば残高が減り持ち物に入る。素材・別店の品は買えない",
              !b1.Ok && b2.Ok && !b3.Ok && !b4.Ok && buy.Points == 10 && buy.CarriedCount("baked_berries") == 2, $"points={buy.Points}");
        var old = JsonNode.Parse(SaveService.Serialize(hw.ExportState()));
        old["hub"].AsObject().Remove("points"); old["hub"].AsObject().Remove("storage");
        var legacy = SaveService.Parse(old.ToJsonString()); var hl = NewHub(); if (legacy.Status == LoadStatus.Ok) hl.ImportState(legacy.Data);
        buy.AddPoints(5); var hp = NewHub(); hp.ImportState(SaveService.Parse(SaveService.Serialize(buy.ExportState())).Data);
        var items = ItemDatabase.AllIds().Select(ItemDatabase.Get).ToList();
        Check("セーブ: ポイントが往復する／旧セーブ（points・storage 欠損、version 据え置き）は0・空で読める。全アイテムに price（素材のみ0）",
              hp.Points == 15 && legacy.Status == LoadStatus.Ok && hl.Points == 0 && hl.Storage.Count == 0 && SaveData.CurrentVersion == 1
              && items.Count >= 23 && items.All(i => (i.Type == ItemType.Material) == (i.Price == 0)) && items.Count(i => i.Type == ItemType.Material) == 4,
              $"points={hp.Points} legacy={legacy.Status} items={items.Count}");

        // ---- (5) 診療所・研究所 ----
        var hub = NewHub();
        var clinic = HubFacilityMenus.TabsFor(map.Facility("clinic"), hub, Charts("c06"));
        var medIds = clinic[0].Rows().Select(r => r.Id).OrderBy(x => x).ToList();
        var foodIds = HubFacilityMenus.ShopTabs("food", hub)[0].Rows().Select(r => r.Id).ToList();
        var nonfood = HubFacilityMenus.ShopTabs("nonfood", hub)[0].Rows().Select(r => ItemDatabase.Get(r.Id)).ToList();
        Check("診療所は薬だけを売買し（回復は無し）、飯店は食品だけ、物産は食品以外の取引可アイテム（薬・投げ物・装備品）",
              medIds.Count >= 3 && medIds.All(i => ItemDatabase.Get(i).IsMedicine) && clinic.Count == 2 && clinic.All(t => t.Title != "回復")
              && foodIds.Count >= 1 && foodIds.All(i => ItemDatabase.Get(i).IsFood)
              && nonfood.All(d => d.Tradable && !d.IsFood) && nonfood.Any(d => d.IsMedicine) && nonfood.Any(d => d.Type == ItemType.BattleHeld),
              $"薬{string.Join("/", medIds)} 食品{string.Join("/", foodIds)} 物産{nonfood.Count}種");
        var lab = HubFacilityMenus.TabsFor(map.Facility("lab"), hub, Charts("c12"));
        var an = lab.FirstOrDefault(t => t.Title == "分析");
        string noShard = an?.Act(null, 1) ?? "";
        hub.AddMaterial(HubUpgradeManager.ShardId, 1);
        string n12 = HubFacilityMenus.AnalysisTab(hub, Charts("c12")).Act(null, 1);
        string nAll = HubFacilityMenus.AnalysisTab(hub, Charts("c12", "c13", "c14", "c16")).Act(null, 1);
        Check("研究所: 診療所の機能はそのまま＋分析（かけら無しは不可、完了チャートに応じて4段階のメモ、かけらは消費しない）",
              lab.Count == 3 && lab[0].Title == "買う" && noShard.Contains("持っていない") && n12.Contains("パル由来") && !n12.Contains("ゼノ")
              && nAll.Contains("ゼノ系") && nAll.Contains("かけらの塊") && nAll.Contains("根と崩落") && hub.HasShard
              && HubData.NotesFor(Charts()).Count == 0 && HubData.NotesFor(Charts("c12", "c13", "c14", "c16")).Count == 4,
              $"tabs={lab.Count} 段階{HubData.NotesFor(Charts("c12", "c13")).Count}");

        // ---- (6) 西の入口・旧ポータル ----
        var bf = map.Fixtures.FirstOrDefault(f => f.Kind == "battle"); var gf = map.Fixtures.FirstOrDefault(f => f.Kind == "gate");
        string tscn = Godot.FileAccess.GetFileAsString("res://Scenes/HubScene.tscn"), cs = Godot.FileAccess.GetFileAsString("res://Scripts/Hub/HubScene.cs");
        Check("西の入口は常時開放で BattleFlowScene へ遷移・戻りは西の入口前。南端にダンジョンゲート。旧 DungeonPortal は削除済み",
              bf is { Area: "west", Scene: "res://Scenes/BattleFlowScene.tscn" } && Godot.FileAccess.FileExists(bf.Scene) && bf.ReturnPosition != null
              && geo.AreaAt(new Vector2(bf.ReturnPosition[0], bf.ReturnPosition[1]) * HubMapDef.Scale) == "west" && !geo.Blocked(new Vector2(bf.ReturnPosition[0], bf.ReturnPosition[1]) * HubMapDef.Scale, half)
              && gf is { Area: "south" } && gf.Pos.Y > 1200
              && !tscn.Contains("DungeonPortal") && !cs.Contains("DungeonPortal"),
              $"battle={bf?.Scene} gate={gf?.Pos}");

        // ---- (7) 追加した本文 ----
        var st7 = new StoryState { MbtiType = "ISTP", Protagonist = "027B", Partner = "004", PlayerName = "ミナト" };
        var host = new Host();
        var it = new EventInterpreter(db, st7, host) { SpeciesName = id => SpeciesDatabase.Instance.Get(id)?.DisplayName ?? id };
        var flow = new StoryFlow(db, st7, it);
        flow.EnterHub().GetAwaiter().GetResult();
        int guard = 0;
        string Expect(HashSet<string> c)
        {
            var l = new List<string>();
            if (c.Contains("c03")) l.Add("warehouse");
            if (c.Contains("c04")) l.Add("bushigaeru_shop");
            if (c.Contains("c05")) l.Add("bulferno_diner");
            if (c.Contains("c06")) l.Add(c.Contains("c12") ? "lab" : "clinic");
            return string.Join(",", l);
        }
        int bad7 = 0;
        while (!st7.PostClear && guard++ < 80)
        {
            var next = flow.AvailableDungeons().FirstOrDefault(d => !st7.ClearedDungeons.Contains(d.Id));
            if (next == null) break;
            flow.OnDungeonResult(new DungeonResult { DungeonId = next.Id }).GetAwaiter().GetResult();
            var fight = flow.TakePendingFight();
            if (fight != null) flow.OnDungeonResult(new DungeonResult { DungeonId = fight, Defeated = true }).GetAwaiter().GetResult();
            string vis = Ids(map.VisibleFacilities(st7.CompletedCharts));
            if (vis != Expect(st7.CompletedCharts)) bad7++;
        }
        string[] added = { "c03_e08_warehouse", "c04_e06_shop", "c05_e07_diner", "c06_e06_clinic", "c12_e07_lab" };
        int idx(string needle) => host.Lines.FindIndex(l => l.Contains(needle));
        int once(string needle) => host.Lines.Count(l => l.Contains(needle));
        Check("追加した本文（倉庫・物産・飯店・診療所・研究所）が一度ずつ流れ、チャート1〜20の通しが完走する（施設の出現は完了に追従）",
              added.All(st7.FiredEvents.Contains) && once("空いた石組みの倉") == 1 && once("板を並べただけの小さな店") == 1 && once("飯屋を開くっす") == 1
              && once("診療所、ということにしようかな") == 1 && once("ヴィオレッタ研究所」") == 1
              && idx("ヴィオレッタ研究所」") > idx("机の上で、二つのかけらが") && idx("飯屋を開くっす") > idx("ヘルガルダの群れの子らが")
              && Enumerable.Range(1, 20).All(c => st7.CompletedCharts.Contains($"c{c:00}")) && st7.PostClear && bad7 == 0
              && Ids(map.VisibleFacilities(st7.CompletedCharts)) == "warehouse,bushigaeru_shop,bulferno_diner,lab" && !host.Lines.Any(l => l.Contains("診療所を開くわ")),
              $"回数={guard} 不一致{bad7} 完了={st7.CompletedCharts.Count} 順序: 飯店{idx("飯屋を開くっす")}/研究所{idx("ヴィオレッタ研究所」")}");
    }

    private static int InventoryManagerCap() => MysteryDungeon.Entities.InventoryManager.MaxCapacity;
}
