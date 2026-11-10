using Godot;

namespace MysteryDungeon.Hub;

// 障害物の仮の見た目（色付きの四角/円）。足元（矩形の下辺中央・円の最下点）が原点で、Y-Sort が効く。
public partial class HubDecor : Node2D
{
    public bool IsCircle { get; set; }
    public Vector2 Size { get; set; }      // 矩形: 世界px。円: (直径, 直径)
    public Color Fill { get; set; } = Colors.Gray;

    public override void _Draw()
    {
        if (IsCircle) DrawCircle(new Vector2(0, -Size.X / 2f), Size.X / 2f, Fill);
        else DrawRect(new Rect2(-Size.X / 2f, -Size.Y, Size.X, Size.Y), Fill);
    }

    public static Color ColorOf(string kind) => kind switch
    {
        "tree" => new Color("#3f7a3f"), "fountain" => new Color("#6fa8dc"), "bench" => new Color("#8b5a2b"),
        "field" => new Color("#8a6a3a"), _ => new Color("#777777"),
    };
}
