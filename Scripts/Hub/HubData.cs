using System;
using System.Collections.Generic;
using System.Linq;
using System.Text.Json;
using System.Text.Json.Serialization;
using Godot;
using MysteryDungeon.Combat;
using MysteryDungeon.Story;

namespace MysteryDungeon.Hub;

// ハコニワの地図・施設・報酬・研究所メモのデータ（Data/story/hub_map.json / rewards.json / lab_notes.json）。
// StoryDatabase とは独立に読む（無くてもストーリー側の検証は壊れない）。

public class HubAreaDef
{
    [JsonPropertyName("id")] public string Id { get; set; } = "";
    [JsonPropertyName("name")] public string Name { get; set; } = "";
    // 区画の多角形（画像座標。町の概略図 740x610 の px）。重なる所は先に書かれた区画が優先。
    [JsonPropertyName("polygon")] public float[][] Polygon { get; set; } = System.Array.Empty<float[]>();

    // 画像座標の点が多角形の内側か（偶奇則）。
    public bool Contains(Vector2 img)
    {
        bool inside = false;
        for (int i = 0, j = Polygon.Length - 1; i < Polygon.Length; j = i++)
        {
            float xi = Polygon[i][0], yi = Polygon[i][1], xj = Polygon[j][0], yj = Polygon[j][1];
            if ((yi > img.Y) != (yj > img.Y) && img.X < (xj - xi) * (img.Y - yi) / (yj - yi) + xi) inside = !inside;
        }
        return inside;
    }
}

// 配置の座標はすべて画像座標（町の概略図の px）。世界座標 = 画像座標 × HubMapDef.Scale。
public class HubSlotDef
{
    [JsonPropertyName("id")] public string Id { get; set; } = "";
    [JsonPropertyName("position")] public float[] Position { get; set; } = new float[2];
    [JsonPropertyName("size")] public float[] Size { get; set; } = new float[2];
    // 入口の向き: N / E / S / W
    [JsonPropertyName("facing")] public string Facing { get; set; } = "S";
    // 入口前の立ち位置（任意。無ければ向きの側に建物の外へ8px）
    [JsonPropertyName("front")] public float[] FrontPos { get; set; }
    public Vector2 Pos => new(Position[0], Position[1]);
    public Rect2 Footprint => HubMapDef.RectAround(Pos, Size);
    public Vector2 Front
    {
        get
        {
            if (FrontPos != null) return new Vector2(FrontPos[0], FrontPos[1]);
            var d = Facing switch { "N" => new Vector2(0, -1), "E" => new Vector2(1, 0), "W" => new Vector2(-1, 0), _ => new Vector2(0, 1) };
            return Pos + d * ((d.X != 0 ? Size[0] : Size[1]) / 2 + 8);
        }
    }
}

public class HubObstacleDef
{
    [JsonPropertyName("id")] public string Id { get; set; } = "";
    // tree / fountain / bench / field
    [JsonPropertyName("kind")] public string Kind { get; set; } = "";
    // rect | circle
    [JsonPropertyName("shape")] public string Shape { get; set; } = "rect";
    [JsonPropertyName("rect")] public float[] Rect { get; set; }       // [x, y, w, h]
    [JsonPropertyName("center")] public float[] Center { get; set; }
    [JsonPropertyName("radius")] public float Radius { get; set; }
    [JsonPropertyName("name")] public string Name { get; set; } = "";
    public bool IsCircle => Shape == "circle";
    public Vector2 CenterPos => new(Center[0], Center[1]);
    public Rect2 Box => new(Rect[0], Rect[1], Rect[2], Rect[3]);
}

public class HubFixtureDef
{
    [JsonPropertyName("id")] public string Id { get; set; } = "";
    // upgrade（寝床・作業台）/ pal_box / resident（住民NPC）/ battle（西の入口）/ gate（ダンジョンゲート）
    [JsonPropertyName("kind")] public string Kind { get; set; } = "";
    [JsonPropertyName("facility_id")] public string FacilityId { get; set; } = "";
    [JsonPropertyName("area")] public string Area { get; set; } = "";
    [JsonPropertyName("position")] public float[] Position { get; set; } = new float[2];
    [JsonPropertyName("name")] public string Name { get; set; } = "";
    [JsonPropertyName("color")] public string Color { get; set; } = "#888888";
    [JsonPropertyName("save")] public bool Save { get; set; }
    [JsonPropertyName("scene")] public string Scene { get; set; } = "";
    [JsonPropertyName("return_position")] public float[] ReturnPosition { get; set; }
    // 見た目の大きさ（画像px）。block が真なら歩けない障害物。stand は押す地点（無ければ position）、trigger はその周りの反応範囲（画像px）。
    [JsonPropertyName("size")] public float[] Size { get; set; }
    [JsonPropertyName("block")] public bool Block { get; set; }
    [JsonPropertyName("stand")] public float[] StandPos { get; set; }
    [JsonPropertyName("trigger")] public float[] Trigger { get; set; } = { 26, 22 };
    [JsonPropertyName("required_facility")] public string RequiredFacility { get; set; } = "";
    [JsonPropertyName("required_level")] public int RequiredLevel { get; set; } = 1;
    public Vector2 ImgPos => new(Position[0], Position[1]);
    public Vector2 Pos => ImgPos * HubMapDef.Scale;
    public Vector2 ImgStand => StandPos != null ? new Vector2(StandPos[0], StandPos[1]) : ImgPos;
    public Vector2 Stand => ImgStand * HubMapDef.Scale;
    public Rect2 Footprint => Size == null ? new Rect2() : HubMapDef.RectAround(ImgPos, Size);
}

public class HubNpcDef
{
    [JsonPropertyName("id")] public string Id { get; set; } = "";
    // 施設の立ち位置（front）からの相対（世界px）
    [JsonPropertyName("offset")] public float[] Offset { get; set; } = new float[2];
}

public class HubGreetingLine
{
    [JsonPropertyName("who")] public string Who { get; set; } = "";
    [JsonPropertyName("text")] public string Text { get; set; } = "";
}

public class HubFacilityDef
{
    [JsonPropertyName("id")] public string Id { get; set; } = "";
    [JsonPropertyName("area")] public string Area { get; set; } = "center";
    [JsonPropertyName("position")] public float[] Position { get; set; } = new float[2];
    [JsonPropertyName("size")] public float[] Size { get; set; } = { 40, 40 };
    // 建物の前（NPC が立ち、Enter で開く地点）。画像座標。
    [JsonPropertyName("front")] public float[] FrontPos { get; set; } = new float[2];
    [JsonPropertyName("name")] public string Name { get; set; } = "";
    // この施設が現れるチャート（完了後）。charts.json の hub_changes に同じ施設IDがある。
    [JsonPropertyName("appears_after")] public string AppearsAfter { get; set; } = "";
    [JsonPropertyName("replaces")] public string Replaces { get; set; } = "";
    [JsonPropertyName("npc")] public List<HubNpcDef> Npc { get; set; } = new();
    // storage / shop / clinic / lab
    [JsonPropertyName("ui")] public string Ui { get; set; } = "";
    // shop / clinic の品揃え: food / nonfood / medicine
    [JsonPropertyName("filter")] public string Filter { get; set; } = "";
    [JsonPropertyName("color")] public string Color { get; set; } = "#888888";
    [JsonPropertyName("greeting")] public List<HubGreetingLine> Greeting { get; set; } = new();
    public Vector2 ImgPos => new(Position[0], Position[1]);
    public Vector2 Pos => ImgPos * HubMapDef.Scale;
    public Vector2 ImgFront => new(FrontPos[0], FrontPos[1]);
    public Vector2 Front => ImgFront * HubMapDef.Scale;
    public Rect2 Footprint => HubMapDef.RectAround(ImgPos, Size);
}

public class HubMapDef
{
    // 画像座標 → 世界座標の倍率（hub_map.json の scale。読み込み時に設定される）。
    public static float Scale { get; private set; } = 4;
    private float _scale = 4;

    [JsonPropertyName("version")] public int Version { get; set; } = 2;
    [JsonPropertyName("currency")] public string Currency { get; set; } = "ポイント";
    [JsonPropertyName("scale")] public float ScaleValue { get => _scale; set { _scale = value; Scale = value; } }
    [JsonPropertyName("mask")] public string Mask { get; set; } = "res://Data/story/hub_walkmask.png";
    [JsonPropertyName("ground")] public string Ground { get; set; } = "res://Assets/Hub/hub_ground.png";
    // 初期位置（画像座標。十字路）
    [JsonPropertyName("spawn")] public float[] Spawn { get; set; } = { 366, 290 };
    // 勧誘した仲間を並べる場所（十字路の東寄りの空き地、画像座標）。1列 per_row 体、step は列・行の間隔。
    [JsonPropertyName("recruit_origin")] public float[] RecruitOrigin { get; set; } = { 380, 292 };
    [JsonPropertyName("recruit_step")] public float[] RecruitStep { get; set; } = { 9, 8 };
    [JsonPropertyName("recruit_per_row")] public int RecruitPerRow { get; set; } = 8;
    [JsonPropertyName("areas")] public List<HubAreaDef> Areas { get; set; } = new();
    [JsonPropertyName("fixtures")] public List<HubFixtureDef> Fixtures { get; set; } = new();
    [JsonPropertyName("facilities")] public List<HubFacilityDef> Facilities { get; set; } = new();
    [JsonPropertyName("slots")] public List<HubSlotDef> Slots { get; set; } = new();
    [JsonPropertyName("obstacles")] public List<HubObstacleDef> Obstacles { get; set; } = new();

    public Vector2 SpawnPos => new Vector2(Spawn[0], Spawn[1]) * Scale;
    // i 番目の勧誘仲間の表示位置（世界座標）
    public Vector2 RecruitPos(int i) => new Vector2(RecruitOrigin[0] + RecruitStep[0] * (i % RecruitPerRow), RecruitOrigin[1] + RecruitStep[1] * (i / RecruitPerRow)) * Scale;

    public static Rect2 RectAround(Vector2 center, float[] size) => new(center - new Vector2(size[0], size[1]) / 2, new Vector2(size[0], size[1]));

    public HubAreaDef Area(string id) => Areas.FirstOrDefault(a => a.Id == id);
    public HubFacilityDef Facility(string id) => Facilities.FirstOrDefault(f => f.Id == id);

    // 完了済みチャートに応じて広場に立っている施設。置き換えられた施設（lab に対する clinic）は除く。
    public List<HubFacilityDef> VisibleFacilities(ICollection<string> completedCharts)
    {
        var shown = Facilities.Where(f => completedCharts.Contains(f.AppearsAfter)).ToList();
        var replaced = shown.Where(f => f.Replaces != "").Select(f => f.Replaces).ToHashSet();
        return shown.Where(f => !replaced.Contains(f.Id)).ToList();
    }
}

public class RewardsDef
{
    [JsonPropertyName("base")] public int Base { get; set; } = 30;
    [JsonPropertyName("per_chart")] public int PerChart { get; set; } = 10;
    // 追加枠（クリア後のダンジョン）に使うチャート番号。
    [JsonPropertyName("extra_chart")] public int ExtraChart { get; set; } = 20;
    [JsonPropertyName("sell_divisor")] public int SellDivisor { get; set; } = 2;

    // ダンジョンを勝ってクリアしたときのポイント。敗北は0。
    public int ClearReward(StoryDatabase db, DungeonDef d, bool defeated)
    {
        if (defeated || d == null) return 0;
        var c = db.Chart(d.Chart);
        int n = c == null ? 1 : c.Kind == "main" ? StoryDatabase.ChartNumber(c.Id) : c.LevelChart > 0 ? c.LevelChart : ExtraChart;
        return Base + PerChart * n;
    }

    public int SellPrice(ItemData item) => item == null || !item.Tradable ? 0 : item.Price / Math.Max(1, SellDivisor);
}

public class LabNoteDef
{
    [JsonPropertyName("after_chart")] public string AfterChart { get; set; } = "";
    [JsonPropertyName("title")] public string Title { get; set; } = "";
    [JsonPropertyName("lines")] public List<string> Lines { get; set; } = new();
}

public static class HubData
{
    public const string Dir = "res://Data/story/";
    private static readonly JsonSerializerOptions Opts = new();
    private static HubMapDef _map; private static RewardsDef _rewards; private static List<LabNoteDef> _notes;

    public static HubMapDef Map => _map ??= Read<HubMapDef>("hub_map.json") ?? new HubMapDef();
    public static RewardsDef Rewards => _rewards ??= Read<RewardsDef>("rewards.json") ?? new RewardsDef();
    public static List<LabNoteDef> LabNotes => _notes ??= Read<List<LabNoteDef>>("lab_notes.json") ?? new();

    public static T Read<T>(string file) where T : class
    {
        if (!Godot.FileAccess.FileExists(Dir + file)) { GD.PushError($"[HubData] {file} が無い"); return null; }
        using var f = Godot.FileAccess.Open(Dir + file, Godot.FileAccess.ModeFlags.Read);
        try { return JsonSerializer.Deserialize<T>(f.GetAsText(), Opts); }
        catch (JsonException e) { GD.PushError($"[HubData] {file}: {e.Message}"); return null; }
    }

    // PNG を Image として読む。取り込み済み（書き出し後の .ctex）ならリソースから、無ければ（ヘッドレスなど）ファイルから直接。
    public static Image LoadImage(string resPath)
    {
        if (ResourceLoader.Exists(resPath) && ResourceLoader.Load(resPath) is Texture2D tex) return tex.GetImage();
        var img = new Image();
        return img.Load(ProjectSettings.GlobalizePath(resPath)) == Error.Ok ? img : null;
    }

    public static Texture2D LoadTexture(string resPath)
    {
        if (ResourceLoader.Exists(resPath) && ResourceLoader.Load(resPath) is Texture2D tex) return tex;
        var img = LoadImage(resPath);
        return img == null ? null : ImageTexture.CreateFromImage(img);
    }

    // 研究所で読めるメモ: 完了したチャートの段階まですべて（古い順）。
    public static List<LabNoteDef> NotesFor(ICollection<string> completedCharts)
        => LabNotes.Where(n => completedCharts.Contains(n.AfterChart)).ToList();
}
