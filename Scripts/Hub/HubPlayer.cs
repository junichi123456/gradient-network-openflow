using Godot;
using MysteryDungeon.Visuals;

namespace MysteryDungeon.Hub;

// Real-time, non-grid movement for the Hub scene - entirely separate
// from the turn-based Entity/GridManager system used in dungeons.
// CharacterBody2D + MoveAndSlide gives smooth free-direction movement
// with real collision against facility/NPC placeholders
// (CollisionShape2D), unlike the dungeon's tile-stepping Entity.MoveTo.
public partial class HubPlayer : CharacterBody2D
{
    [Export] public float Speed { get; set; } = 300f;
    [Export] public Color DebugColor { get; set; } = Colors.Yellow;

    // Cleared while PartySetupUI/DungeonSelectUI is open (see HubScene,
    // which is the single coordinator deciding when an overlay owns
    // input) so the player can't wander around behind the panel.
    public bool InputEnabled { get; set; } = true;

    // 歩ける土地の幾何（マスク＋障害物）。HubScene が渡す。無ければ（テスト用）物理だけで動く。
    public HubGeometry Geometry { get; set; }

    private const float VisualSize = 28f;

    public override void _Ready()
    {
        // Feet-anchored (Offset shifts the sprite up so its bottom edge
        // sits at this node's origin) - HubScene has y_sort_enabled too,
        // so the player needs the same Y-Sort-correct anchor as dungeon
        // entities (see Entity._Ready()).
        var visual = new Sprite2D
        {
            Texture = SpriteTextureLibrary.GetTexture("", DebugColor, (int)VisualSize),
            Centered = true,
        };
        // Offset.y must be -halfHeight of the ACTUAL loaded texture (not
        // the VisualSize placeholder constant) - a real, non-VisualSize
        // asset sized off VisualSize would put its bottom edge away from
        // local Y=0, breaking the feet anchor Y-Sort depends on.
        visual.Offset = new Vector2(0, -visual.Texture.GetHeight() / 2f);
        AddChild(visual);
    }

    public override void _PhysicsProcess(double delta)
    {
        if (!InputEnabled)
        {
            Velocity = Vector2.Zero;
            MoveAndSlide();
            return;
        }

        // Input.GetVector normalizes the result, so diagonal movement
        // isn't faster than cardinal movement.
        var input = Input.GetVector("ui_left", "ui_right", "ui_up", "ui_down");
        Velocity = input * Speed;
        if (Geometry != null && delta > 0)
        {
            // 土地の外・障害物には入らない（軸ごとに滑る）。建物など StaticBody2D との衝突は MoveAndSlide が担う。
            var to = Geometry.Slide(Position, Velocity * (float)delta, HubWorld.PlayerHalf);
            Velocity = (to - Position) / (float)delta;
        }
        MoveAndSlide();
    }
}
