using System;
using Godot;
using MysteryDungeon.Visuals;

namespace MysteryDungeon.Hub;

// hub_map.json から町の概略図の形の世界（地面・障害物の見た目・カメラ・据え置きの設備）と、広場の施設ノードを組み立てる。
// 仮素材（色付きの四角＋名札）。ノードの組み立てだけで、進行の判断は HubScene が持つ。
public static class HubWorld
{
    public static readonly Vector2 PlayerHalf = new(14, 14);   // HubPlayer の CollisionShape（28x28）の半分

    public static Color Hex(string s) => Color.FromHtml(s);

    public static Label Tag(string text, Vector2 pos)
    {
        var l = new Label { Text = text, Position = pos, ZIndex = 5 };
        l.AddThemeColorOverride("font_color", Colors.White);
        l.AddThemeColorOverride("font_outline_color", Colors.Black);
        l.AddThemeConstantOverride("outline_size", 4);
        return l;
    }

    // 地面（土地を色で塗った1枚のテクスチャ。最近傍で Scale 倍）・障害物の見た目・カメラ。
    // 歩ける範囲の判定は HubGeometry（マスク）が持つ。カメラの可動域は土地の外接矩形。
    public static void BuildStatic(Node2D root, HubMapDef map, HubGeometry geo, HubPlayer player)
    {
        float s = HubMapDef.Scale;
        var tex = HubData.LoadTexture(map.Ground);
        var ground = new Sprite2D { Name = "Ground", Texture = tex, Centered = false, Scale = new Vector2(s, s), ZIndex = -10, TextureFilter = CanvasItem.TextureFilterEnum.Nearest };
        root.AddChild(ground);

        var decor = new Node2D { Name = "Decor", YSortEnabled = true };
        root.AddChild(decor);
        foreach (var o in map.Obstacles)
        {
            var d = new HubDecor { Name = o.Id, Fill = HubDecor.ColorOf(o.Kind) };
            if (o.IsCircle) { d.IsCircle = true; d.Size = new Vector2(o.Radius * 2 * s, o.Radius * 2 * s); d.Position = new Vector2(o.Center[0], o.Center[1] + o.Radius) * s; }
            else { d.Size = new Vector2(o.Rect[2], o.Rect[3]) * s; d.Position = new Vector2(o.Rect[0] + o.Rect[2] / 2, o.Rect[1] + o.Rect[3]) * s; }
            decor.AddChild(d);
            if (o.Name != "") d.AddChild(Tag(o.Name, new Vector2(-30, -d.Size.Y - 24)));
        }

        player.Geometry = geo;
        var cam = new Camera2D
        {
            Name = "Camera2D",
            LimitLeft = (int)geo.Bounds.Position.X,
            LimitTop = (int)geo.Bounds.Position.Y,
            LimitRight = (int)geo.Bounds.End.X,
            LimitBottom = (int)geo.Bounds.End.Y,
        };
        player.AddChild(cam);
    }

    public static RectangleShape2D Box(float w, float h) => new() { Size = new Vector2(w, h) };

    // 据え置きの設備（寝床・作業台・パルボックス・ダンジョンゲート・住民NPC・対戦広場の入口）。
    // 建物（size あり）は position に見た目、押す地点（Area2D）は stand に置く。歩けない建物は HubGeometry が障害物にする。
    public static void BuildFixtures(Node2D root, HubMapDef map, Action<HubFixtureDef> onBattle, Func<bool> blocked, Action<HubFixtureDef> afterUpgrade)
    {
        float s = HubMapDef.Scale;
        foreach (var f in map.Fixtures)
        {
            Node2D node;
            var trig = Box(f.Trigger[0] * s, f.Trigger[1] * s);
            switch (f.Kind)
            {
                case "upgrade":
                    var fac = new HubFacility { FacilityId = f.FacilityId, DebugColor = Hex(f.Color) };
                    if (f.Save) fac.AfterAccept = () => afterUpgrade?.Invoke(f);
                    fac.AddChild(new CollisionShape2D { Shape = trig });
                    node = fac; break;
                case "pal_box":
                    var box = new HubPalBoxTrigger { PartySetupUIPath = "../UILayer/PartySetupUI", DebugColor = Hex(f.Color) };
                    box.AddChild(new CollisionShape2D { Shape = trig });
                    node = box; break;
                case "gate":
                    var gate = new HubDungeonGateTrigger { DungeonSelectUIPath = "../UILayer/DungeonSelectUI", DebugColor = Hex(f.Color) };
                    gate.AddChild(new CollisionShape2D { Shape = trig });
                    node = gate; break;
                case "resident":
                    node = new HubPalNpc { RequiredFacilityId = f.RequiredFacility, RequiredLevel = f.RequiredLevel };
                    break;
                case "battle":
                    var spot = new HubSpot { Hint = "Enterで対戦広場へ入る。", Blocked = blocked, OnInteract = () => onBattle?.Invoke(f) };
                    spot.AddChild(new CollisionShape2D { Shape = trig });
                    spot.AddChild(new Sprite2D { Texture = SpriteTextureLibrary.GetTexture("", Hex(f.Color), 48), Centered = true });
                    node = spot; break;
                default:
                    GD.PushWarning($"[Hub] 不明な fixture kind '{f.Kind}'");
                    continue;
            }
            node.Name = f.Id; node.Position = f.Stand;
            root.AddChild(node);
            if (f.Block && f.Size != null)
            {
                // 建物の見た目（position に、色付きの四角＋名札）。
                var body = new Node2D { Name = "Body_" + f.Id, Position = f.Pos };
                var sz = new Vector2(f.Size[0], f.Size[1]) * s;
                body.AddChild(new ColorRect { Color = Hex(f.Color), Position = -sz / 2, Size = sz, MouseFilter = Control.MouseFilterEnum.Ignore });
                if (f.Name != "") body.AddChild(Tag(f.Name, new Vector2(-sz.X / 2, -sz.Y / 2 - 28)));
                root.AddChild(body);
            }
            else if (f.Name != "") node.AddChild(Tag(f.Name, new Vector2(-60, -52)));
        }
    }

    // 広場の施設1つ。建物（通れない。見た目は position・size）＋建物の前（front）で Enter で開く地点＋立ち位置のNPC。
    public static Node2D BuildPlazaFacility(HubFacilityDef f, Action<HubFacilityDef> onUse, Func<bool> blocked)
    {
        float s = HubMapDef.Scale;
        var sz = new Vector2(f.Size[0], f.Size[1]) * s;
        var root = new Node2D { Name = "Plaza_" + f.Id, Position = f.Pos };
        var body = new StaticBody2D { Name = "Building" };
        body.AddChild(new CollisionShape2D { Shape = Box(sz.X, sz.Y) });
        body.AddChild(new ColorRect { Color = Hex(f.Color), Position = -sz / 2, Size = sz, MouseFilter = Control.MouseFilterEnum.Ignore });
        root.AddChild(body);
        root.AddChild(Tag(f.Name, new Vector2(-sz.X / 2, -sz.Y / 2 - 28)));

        var front = f.Front - f.Pos;
        var spot = new HubSpot { Name = "Spot", Hint = $"Enterで{f.Name}へ。", Blocked = blocked, OnInteract = () => onUse?.Invoke(f) };
        spot.AddChild(new CollisionShape2D { Shape = Box(30 * s, 26 * s), Position = front });
        root.AddChild(spot);

        foreach (var n in f.Npc)
        {
            var npc = new Node2D { Name = "Npc_" + n.Id, Position = front + new Vector2(n.Offset[0], n.Offset[1]) };
            var tex = SpriteTextureLibrary.GetTexture("", Colors.Gold, 24);
            npc.AddChild(new Sprite2D { Texture = tex, Centered = true, Offset = new Vector2(0, -tex.GetHeight() / 2f) });
            root.AddChild(npc);
        }
        return root;
    }
}
