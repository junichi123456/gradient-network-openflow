using System;
using System.Collections.Generic;
using System.Linq;
using Godot;

namespace MysteryDungeon.Hub;

// 町の概略図の形をした歩ける土地の幾何（純粋な計算。ノードは作らない）。
// 歩ける所 = 歩行マスク（hub_walkmask.png。画像 1px = 世界 Scale px）が 0 でない所 かつ 障害物の外。
// 障害物 = hub_map.json の obstacles[]（大木・噴水・ベンチ・木・畑）と、block な設備（寝床・作業台・パルボックス）。
// includeFacilities を真にすると、広場の施設の建物も障害物に数える（到達性の検査用。実行時の建物は StaticBody2D が担う）。
public class HubGeometry
{
    private readonly record struct Obs(bool Circle, Rect2 Box, Vector2 Center, float Radius);

    public readonly int MaskW, MaskH;
    public readonly float Scale;
    // 歩ける土地の外接矩形（世界座標）。カメラの可動域。
    public Rect2 Bounds;
    private readonly byte[] _cells;
    private readonly List<Obs> _obs = new();
    private readonly HubMapDef _map;

    public HubGeometry(HubMapDef map, bool includeFacilities = false)
    {
        _map = map; Scale = HubMapDef.Scale;
        var img = HubData.LoadImage(map.Mask);
        if (img == null || img.IsEmpty()) throw new InvalidOperationException($"[HubGeometry] マスクを読めない: {map.Mask}");
        img.Convert(Image.Format.L8);
        MaskW = img.GetWidth(); MaskH = img.GetHeight(); _cells = img.GetData();

        int x0 = MaskW, y0 = MaskH, x1 = -1, y1 = -1;
        for (int y = 0; y < MaskH; y++)
            for (int x = 0; x < MaskW; x++)
                if (_cells[y * MaskW + x] != 0) { x0 = Math.Min(x0, x); y0 = Math.Min(y0, y); x1 = Math.Max(x1, x); y1 = Math.Max(y1, y); }
        Bounds = new Rect2(x0 * Scale, y0 * Scale, (x1 + 1 - x0) * Scale, (y1 + 1 - y0) * Scale);

        foreach (var o in map.Obstacles)
            _obs.Add(o.IsCircle ? new Obs(true, default, o.CenterPos * Scale, o.Radius * Scale) : new Obs(false, Scaled(o.Box), default, 0));
        foreach (var f in map.Fixtures.Where(f => f.Block && f.Size != null)) _obs.Add(new Obs(false, Scaled(f.Footprint), default, 0));
        if (includeFacilities)
            foreach (var f in map.Facilities) _obs.Add(new Obs(false, Scaled(f.Footprint), default, 0));
    }

    private Rect2 Scaled(Rect2 r) => new(r.Position * Scale, r.Size * Scale);

    // マスクの値（0 不可 / 128 土地 / 255 道）。範囲外は 0。
    public int MaskAt(Vector2 world)
    {
        int cx = (int)Math.Floor(world.X / Scale), cy = (int)Math.Floor(world.Y / Scale);
        return cx < 0 || cy < 0 || cx >= MaskW || cy >= MaskH ? 0 : _cells[cy * MaskW + cx];
    }

    // 区画（画像座標の多角形）。先に書かれた区画が優先。どれでもなければ ""。
    public string AreaAt(Vector2 world)
    {
        var img = world / Scale;
        return _map.Areas.FirstOrDefault(a => a.Contains(img))?.Id ?? "";
    }

    public bool InObstacle(Vector2 center, Vector2 half)
    {
        var box = new Rect2(center - half, half * 2);
        foreach (var o in _obs)
        {
            if (!o.Circle) { if (o.Box.Intersects(box)) return true; continue; }
            var near = new Vector2(Math.Clamp(o.Center.X, box.Position.X, box.End.X), Math.Clamp(o.Center.Y, box.Position.Y, box.End.Y));
            if (near.DistanceSquaredTo(o.Center) < o.Radius * o.Radius) return true;
        }
        return false;
    }

    // 主人公の矩形（中心 center、半幅 half）が、マスクの不可の画素か障害物に触れるか。
    public bool Blocked(Vector2 center, Vector2 half)
    {
        int cx0 = (int)Math.Floor((center.X - half.X) / Scale), cx1 = (int)Math.Floor((center.X + half.X - 0.001f) / Scale);
        int cy0 = (int)Math.Floor((center.Y - half.Y) / Scale), cy1 = (int)Math.Floor((center.Y + half.Y - 0.001f) / Scale);
        for (int cy = cy0; cy <= cy1; cy++)
            for (int cx = cx0; cx <= cx1; cx++)
                if (cx < 0 || cy < 0 || cx >= MaskW || cy >= MaskH || _cells[cy * MaskW + cx] == 0) return true;
        return InObstacle(center, half);
    }

    // 軸ごとに1pxずつ進める簡易移動（当たったらその軸は止まり、もう一方の軸には滑る）。
    public Vector2 Slide(Vector2 pos, Vector2 delta, Vector2 half)
    {
        var p = pos;
        for (int axis = 0; axis < 2; axis++)
        {
            float d = axis == 0 ? delta.X : delta.Y;
            int steps = (int)Math.Ceiling(Math.Abs(d));
            float s = Math.Sign(d);
            for (int i = 0; i < steps; i++)
            {
                float stepLen = Math.Min(1f, Math.Abs(d) - i);
                var q = p;
                if (axis == 0) q.X += s * stepLen; else q.Y += s * stepLen;
                if (Blocked(q, half)) break;
                p = q;
            }
        }
        return p;
    }

    // start から、主人公が歩いて行ける格子点（step 世界px 間隔、4近傍）の集合。
    public HashSet<(int X, int Y)> Flood(Vector2 start, Vector2 half, float step = 8)
    {
        var seen = new HashSet<(int, int)>(); var q = new Queue<(int, int)>();
        if (Blocked(start, half)) return seen;
        seen.Add((0, 0)); q.Enqueue((0, 0));
        var dirs = new[] { (1, 0), (-1, 0), (0, 1), (0, -1) };
        while (q.Count > 0)
        {
            var (x, y) = q.Dequeue();
            foreach (var (dx, dy) in dirs)
            {
                var n = (x + dx, y + dy);
                if (seen.Contains(n) || Blocked(start + new Vector2(n.Item1, n.Item2) * step, half)) continue;
                seen.Add(n); q.Enqueue(n);
            }
        }
        return seen;
    }

    // Flood の結果のうち target の近く（step 以内）に届いている点があり、target 自身も歩ける。
    public bool Reaches(HashSet<(int X, int Y)> flood, Vector2 start, Vector2 target, Vector2 half, float step = 8)
    {
        if (Blocked(target, half)) return false;
        int gx = (int)Math.Round((target.X - start.X) / step), gy = (int)Math.Round((target.Y - start.Y) / step);
        for (int dx = -1; dx <= 1; dx++)
            for (int dy = -1; dy <= 1; dy++)
                if (flood.Contains((gx + dx, gy + dy)) && (start + new Vector2(gx + dx, gy + dy) * step).DistanceTo(target) <= step * 1.5f) return true;
        return false;
    }
}
