package jp.mcserver.plugin;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import jp.mcserver.core.raid.Attire;
import jp.mcserver.core.raid.AttendantDefinition;
import jp.mcserver.core.raid.HollowGuardDefinition;
import jp.mcserver.core.raid.KnightDefinition;
import jp.mcserver.core.raid.MadKingDefinition;
import jp.mcserver.core.raid.PilgrimDefinition;
import jp.mcserver.core.raid.WeaverDefinition;
import jp.mcserver.core.raid.RaidDrop;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.Trident;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.entity.ProjectileLaunchEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.projectiles.ProjectileSource;

/**
 * レイド個体の検証用プラグイン（§12）。
 *
 * <p>コマンド
 * <ul>
 *   <li>{@code /raid spawn [knight|hollow|king]} — 足元に召喚する（省略すると騎士型）</li>
 *   <li>{@code /raid despawn} — 召喚した個体をすべて除去する</li>
 *   <li>{@code /raid info} — 状態を表示する</li>
 *   <li>{@code /raid god} — 自分の体力を減らさない（検証用の切り替え）</li>
 *   <li>{@code /raid calibrate} — モデルの原点を較正する立方体を出す（§7）</li>
 *   <li>{@code /raid dump} — 表示へ送っている変換と当たり判定の位置を数値で出す</li>
 * </ul>
 */
public final class RaidPlugin extends JavaPlugin implements Listener {

    private final List<RaidBoss> active = new ArrayList<>();

    /** 狂王が戦場に置くブロックの台帳。 */
    private final FieldBlocks fieldBlocks = new FieldBlocks(this);

    /** 会場を最初の姿へ戻す係。 */
    private final ArenaField arenaField = new ArenaField(this);

    /** 参加した人へ配るリソースパック。 */
    private final RaidPack pack = new RaidPack(this);

    /**
     * 飛び道具の発射地点（§12.6）。
     *
     * <p>遠くから放たれた攻撃を通さないため、<b>撃った位置</b>を覚えておく。
     * 射手の現在位置で見ると、遠くから撃って踏み込むだけで通ってしまう。
     */
    private final Map<UUID, Location> launchPoints = new HashMap<>();

    /**
     * 体力を減らさないプレイヤー（検証用）。
     *
     * <p><b>ダメージそのものは通す。</b>減った体力を次tickで元へ戻す形にしているため、
     * ハートが一度減って戻り、当たったことが目で分かる。死ぬ一撃だけは無効にする。
     * 個体側の命中の記録（激昂の判定）もそのまま働く。
     */
    private final Set<UUID> unkillable = new HashSet<>();

    /** 開催の進行（§12.1）。 */
    private final RaidHost host = new RaidHost(this);
    private final RaidReturn homecoming = new RaidReturn(this);

    /** 鍛治型による防具の外装（§12.4）。 */
    private final AttireForge forge = new AttireForge(this);

    /** 外装の背の飾り。 */
    private final AttireWearer wearer = new AttireWearer(this, forge);
    private final AttireSteed steed = new AttireSteed(this, forge);

    /** ドロップの抽選に使う乱数。 */
    private final java.util.Random random = new java.util.Random();

    /** 較正用に出した表示エンティティ（`raid_model_spec.md` §7）。 */
    private final List<Entity> calibration = new ArrayList<>();

    /** 地下鉄インフラ（`rail_infra_spec.md`）。 */
    private final jp.mcserver.plugin.rail.RailModule rail =
            new jp.mcserver.plugin.rail.RailModule(this);

    /**
     * 世界協議（`world_council_spec.md`）。国庫データ（{@code NationLedger}）は
     * {@link #rail} が開くものを共有するため、{@code rail.enable()} の後に組み立てる。
     */
    private jp.mcserver.plugin.worldcouncil.WorldCouncilModule worldCouncil;

    /**
     * 競馬専用ワールド（`minecraft_server_spec.md` §27、試験実装）。国庫データは
     * {@link #rail} が開くものを共有するため、{@code rail.enable()} の後に組み立てる。
     */
    private jp.mcserver.plugin.racing.RacingModule racing;
    /** 世界政府の作物買取所（§14.5）。レイドの会場は集計に含めない。 */
    private final jp.mcserver.plugin.produce.ProduceModule produce =
            new jp.mcserver.plugin.produce.ProduceModule(this, java.util.Set.of(RaidArena.WORLD, RaidArena.BUILT_WORLD));
    /** 闘技場（§28）。レイドの会場からは入れない。 */
    private final jp.mcserver.plugin.arena.FightModule fight =
            new jp.mcserver.plugin.arena.FightModule(this,
                    player -> RaidArena.isArena(player.getLocation())
                            ? "レイドの会場からは入れません" : null,
                    player -> pack.warnIfMissing(player));
    /** 一般の敵対モブ（§1.5）。 */
    private final jp.mcserver.plugin.mob.GuardBeeModule guardBees =
            new jp.mcserver.plugin.mob.GuardBeeModule(this);

    @Override
    public void onEnable() {
        MemoryGround.prepare();
        getServer().getPluginManager().registerEvents(this, this);
        // 村人の取引テーブル（§3.2）。レイドとは独立だが、常駐の購読はここへ集約する
        getServer().getPluginManager().registerEvents(new VillagerTradeFilter(getLogger()), this);
        // 『消滅の呪い』の全面付与（§3.1）。1経路でも漏れると蓄積の抜け道になる
        getServer().getPluginManager()
                .registerEvents(new VanishingCurseEnforcer(getLogger()), this);
        // 除外要素（§1.4）のモブ禁止と、交配クールダウンの軽減
        getServer().getPluginManager().registerEvents(new MobSpawnRestrictions(), this);
        getServer().getPluginManager().registerEvents(new BreedingCooldown(), this);
        // クッションの座る機能の無効化（§1.4）
        getServer().getPluginManager().registerEvents(new CushionSitRestriction(), this);
        // 開催の進行（§12.1）。登録・告知・開始・制限時間を回す
        getServer().getPluginManager().registerEvents(host, this);
        getServer().getPluginManager().registerEvents(homecoming, this);
        // レイド専用次元の保護（設置・破壊・PvP の禁止）
        getServer().getPluginManager().registerEvents(RaidArena.guard(), this);
        // 狂王が置いた城壁と高台。前回の異常終了で残っていれば片付ける
        getServer().getPluginManager().registerEvents(fieldBlocks, this);
        // 会場でログアウトした人が元の場所へ戻れるよう、あれば先に読み込んでおく
        RaidArena.preload(this);
        fieldBlocks.recover();
        arenaField.enable();
        host.start();
        // 個体のモデル。jar と同じ中身のパックを、参加した人へ配る
        pack.enable();
        // 鍛治型の外装（§12.4）
        getServer().getPluginManager().registerEvents(forge, this);
        getServer().getPluginManager().registerEvents(wearer, this);
        forge.register();
        wearer.enable();
        steed.enable();
        // 地下鉄インフラ（rail_infra_spec.md）。レイドとは独立な別系統
        rail.enable();
        // 世界協議（world_council_spec.md）。国庫データは rail が開いた NationLedger を共有する
        if (rail.ledger() != null) {
            worldCouncil = new jp.mcserver.plugin.worldcouncil.WorldCouncilModule(this, rail.ledger());
            worldCouncil.enable();
        } else {
            getLogger().warning("nation.db を開けなかったため、世界協議を無効のままにします");
        }
        // 競馬専用ワールド（minecraft_server_spec.md §27、試験実装）。国庫データは
        // rail が開いた NationLedger を共有する
        if (rail.ledger() != null) {
            racing = new jp.mcserver.plugin.racing.RacingModule(this, rail.ledger());
            racing.enable();
        } else {
            getLogger().warning("nation.db を開けなかったため、競馬専用ワールドを無効のままにします");
        }
        // 世界政府の作物買取所（§14.5）
        produce.enable();
        // 闘技場（§28）
        fight.enable();
        // 一般の敵対モブ（§1.5）
        guardBees.enable();
        // jar の日時を出す。差し替えたつもりで古い jar が動いている、という取り違えを防ぐ
        getLogger().info("レイド検証プラグインを有効化しました（jar " + jarStamp() + "）");
    }

    @Override
    public void onDisable() {
        // 開催中なら畳む。報酬は配らない（§12.5）
        host.stop();
        homecoming.settle();
        // 遊んでいる人を元の場所へ返す。預かった持ち物もここで戻す
        fight.disable();
        guardBees.disable();
        // 表示エンティティを残さない（§12.6 の死活管理）
        despawnAll();
        fieldBlocks.restoreAll();
        wearer.disable();
        steed.disable();
        forge.unregister();
        pack.disable();
        if (worldCouncil != null) {
            worldCouncil.disable();
        }
        if (racing != null) {
            racing.disable();
        }
        produce.disable();
        rail.disable();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("プレイヤーから実行してください");
            return true;
        }
        String action = args.length > 0 ? args[0] : "info";
        // 開催の指示（登録・告知・開始）は RaidHost が受け持つ
        if (host.handle(player, args)) {
            return true;
        }
        switch (action) {
            case "spawn" -> {
                if (KnightDefinition.authoredModels()) {
                    pack.warnIfMissing(player);
                }
                String species = args.length > 1 ? args[1] : "knight";
                clearArena(player);
                switch (species) {
                    case "king" -> {
                        // 地形を作り変えるため、会場では床の真ん中に合わせる
                        Location at = RaidArena.isArena(player.getLocation())
                                ? RaidArena.center(player.getWorld()) : player.getLocation();
                        MadKingBoss boss = new MadKingBoss(this, at);
                        boss.spawn();
                        active.add(boss);
                        player.sendMessage("覇権の狂王を召喚しました（参加人数 "
                                + boss.participants() + " / 体力 " + boss.maxHealth()
                                + "）。体力70%と35%で戦場が作り変わります");
                        if (!RaidArena.isArena(player.getLocation())) {
                            player.sendMessage("§7半径30の平らな場所か、会場（/raid warp）で戦ってください。"
                                    + "城壁と高台は終わると元に戻ります");
                        }
                    }
                    case "pilgrim" -> {
                        // 巡礼路は半径22まで広がる。会場では床の真ん中に合わせる
                        Location at = RaidArena.isArena(player.getLocation())
                                ? RaidArena.center(player.getWorld()) : player.getLocation();
                        PilgrimBoss boss = new PilgrimBoss(this, at);
                        boss.spawn();
                        active.add(boss);
                        player.sendMessage("不帰の巡礼者を召喚しました（参加人数 "
                                + boss.participants() + " / 体力 " + boss.maxHealth() + "）");
                        player.sendMessage("§3▼低い鈴は引き寄せ §6▲高い鈴は引き離す。"
                                + "§7列の最後尾の亡者を3体打って送ると、弱点（頭と笠）が開く");
                        if (!RaidArena.isArena(player.getLocation())) {
                            player.sendMessage("§7半径30の平らな場所か、会場（/raid warp）で戦ってください");
                        }
                    }
                    case "weaver" -> {
                        // 糸は最大24ブロック伸びる。会場では床の真ん中に合わせる
                        Location at = RaidArena.isArena(player.getLocation())
                                ? RaidArena.center(player.getWorld()) : player.getLocation();
                        WeaverBoss boss = new WeaverBoss(this, at);
                        boss.spawn();
                        active.add(boss);
                        player.sendMessage("綻びの織女を召喚しました（参加人数 "
                                + boss.participants() + " / 体力 " + boss.maxHealth() + "）");
                        player.sendMessage("§7糸そのものは無害。§f白く光った糸は星§7が、§b青く光った糸は月§7が走る。"
                                + "体が糸で覆われたら手を止めろ");
                        if (!RaidArena.isArena(player.getLocation())) {
                            player.sendMessage("§7半径30の平らな場所か、会場（/raid warp）で戦ってください");
                        }
                    }
                    case "attendant" -> {
                        // 景色を丸ごと描き直すため、会場では床の真ん中に合わせる
                        boolean arena = RaidArena.isArena(player.getLocation());
                        Location at = arena ? RaidArena.center(player.getWorld()) : player.getLocation();
                        AttendantBoss boss = new AttendantBoss(this, at);
                        boss.spawn();
                        active.add(boss);
                        player.sendMessage("追憶の近衛を召喚しました（参加人数 "
                                + boss.participants() + " / 体力 " + boss.maxHealth()
                                + "）。体力80%と60%で形態が変わります");
                        player.sendMessage("§7連撃（§f王宮六連§7・§f花嵐§7など）を、近くで、誰も当たらず盾も使わずに"
                                + "最後まで避けきると、頭が開く");
                        if (!arena) {
                            player.sendMessage("§7ここでは武器だけが変わり、景色は変わりません。"
                                    + "次元の移動は会場（/raid warp）で見られます");
                        }
                    }
                    case "hollow" -> {
                        HollowGuardBoss boss = new HollowGuardBoss(this, player.getLocation());
                        boss.spawn();
                        active.add(boss);
                        player.sendMessage("虚刃の衛士を召喚しました（体力66%から特殊系統が解禁されます）");
                    }
                    default -> {
                        KnightBoss boss = new KnightBoss(this, player.getLocation());
                        boss.spawn();
                        active.add(boss);
                        player.sendMessage("騎士型を召喚しました（参加人数 "
                                + boss.participants() + " / 体力 " + boss.maxHealth() + "）");
                    }
                }
            }
            case "despawn" -> {
                int count = despawnAll();
                player.sendMessage(count + " 体を除去しました");
            }
            case "calibrate" -> {
                clearCalibration();
                // ブロックの中心・地表に置く。座標が読みやすいほうがずれを測れる
                Location at = player.getLocation().getBlock().getLocation().add(0.5, 0, 0.5);
                calibration.addAll(Calibration.spawn(at));
                player.sendMessage("較正用の立方体を " + format(at)
                        + " から東へ4つ並べました");
                for (int i = 0; i < Calibration.LABELS.size(); i++) {
                    player.sendMessage("§7  " + (i + 1) + "つめ（西から）: §f"
                            + Calibration.LABELS.get(i));
                }
                player.sendMessage("§7モデル本来の色: 上=黄緑 下=赤 北=青 南=黄 西=白 東=黒");
                player.sendMessage("§7各立方体の§f天面の色§7と§f北面の色§7を読めば、"
                        + "掛かっている回転が一意に決まります");
                player.sendMessage("§7赤い小さな印がエンティティの位置です。"
                        + "立方体の§f中心§7に印があれば原点は想定どおりです");
                player.sendMessage("§7マゼンタの角がモデル座標 (0,0,0) です");
                player.sendMessage("§7消すときは /raid despawn");
            }
            case "axes" -> {
                clearCalibration();
                Location at = player.getLocation().getBlock().getLocation().add(0.5, 1, 0.5);
                calibration.addAll(Axes.spawn(at));
                player.sendMessage("基準の十字を " + format(at) + " から東へ2つ出しました");
                for (int i = 0; i < Axes.LABELS.size(); i++) {
                    player.sendMessage("§7  " + (i + 1) + "つめ（西から）: §f"
                            + Axes.LABELS.get(i));
                }
                player.sendMessage("§7棒は部位とまったく同じ手順で出しています。"
                        + "指す向きが上のとおりなら、描画へ渡す行列は正しいということです");
                player.sendMessage("§7F3 で向きを確かめてください。消すときは /raid despawn");
            }
            case "dump" -> {
                if (active.isEmpty()) {
                    player.sendMessage("召喚中の個体はありません");
                } else {
                    active.forEach(boss -> boss.describe().forEach(line -> {
                        player.sendMessage(line);
                        getLogger().info(line);
                    }));
                    player.sendMessage("§7同じ内容をサーバーのログにも出しました");
                }
            }
            case "model" -> {
                String mode = args.length > 1 ? args[1] : "";
                switch (mode) {
                    case "authored" -> switchModels(player, true);
                    case "vanilla" -> switchModels(player, false);
                    default -> {
                        player.sendMessage("いまの見た目: "
                                + (KnightDefinition.authoredModels()
                                        ? "描いたモデル" : "バニラの素材")
                                + "（全個体で共通）");
                        player.sendMessage("§7/raid model authored"
                                + " … リソースパックで描いたモデルを使う");
                        player.sendMessage("§7/raid model vanilla"
                                + " … バニラの素材を寸法どおりに引き伸ばす");
                    }
                }
            }
            case "attire" -> attire(player, args);
            case "god" -> {
                if (unkillable.remove(player.getUniqueId())) {
                    player.sendMessage("体力を通常に戻しました");
                } else {
                    unkillable.add(player.getUniqueId());
                    player.sendMessage("体力を減らさないようにしました（当たった演出は残ります）");
                }
            }
            default -> {
                if (active.isEmpty()) {
                    player.sendMessage("召喚中の個体はありません");
                } else {
                    active.forEach(boss -> player.sendMessage(boss.status()));
                }
            }
        }
        return true;
    }

    /** 着ている防具を持ち物へ戻す。入りきらなければ足元へ落とす。 */
    private static void undress(Player player) {
        ItemStack[] worn = player.getInventory().getArmorContents();
        player.getInventory().setArmorContents(new ItemStack[4]);
        for (ItemStack old : worn) {
            if (old != null && !old.isEmpty()) {
                RaidLoot.give(player, old);
            }
        }
    }

    /** 鍛治型の外装の確認（`/raid attire`）。 */
    private void attire(Player player, String[] args) {
        String what = args.length > 1 ? args[1] : "";
        Attire attire = Attire.of(switch (args.length > 2 ? args[2] : "") {
            case "hollow" -> "hollow_guard";
            case "king" -> "mad_king";
            default -> args.length > 2 ? args[2] : "";
        }).orElse(null);
        if (what.equals("off")) {
            undress(player);
            player.sendMessage("防具を外し、持ち物へ戻しました");
            return;
        }
        if (attire == null || !Set.of("template", "wear", "stand", "horse").contains(what)) {
            player.sendMessage("§7/raid attire template <個体> [個数] … 鍛治型を受け取る");
            player.sendMessage("§7/raid attire wear <個体> [素材] [染料] … 仕立て済みの一式を着る");
            player.sendMessage("§7/raid attire stand <個体> [素材] [染料] … 仕立て済みの一式を着た防具立てを置く");
            player.sendMessage("§7/raid attire horse <個体> [素材] [染料] … 馬鎧を着た馬を出す（素材を省くと、個体が落とす馬鎧）");
            player.sendMessage("§7/raid attire off … 防具を外して持ち物へ戻す");
            player.sendMessage("§7個体: knight / hollow / king / pilgrim / weaver / attendant　"
                    + "素材: leather copper chainmail iron golden diamond netherite　染料: red blue など");
            return;
        }
        if (what.equals("template")) {
            int amount;
            try {
                amount = args.length > 3 ? Math.clamp(Integer.parseInt(args[3]), 1, 64) : 4;
            } catch (NumberFormatException wrong) {
                player.sendMessage("§c個数は数字で指定してください");
                return;
            }
            RaidLoot.give(player, forge.template(attire, amount));
            player.sendMessage("鍛冶台に「鍛治型・防具・染料」の順で置いてください");
            return;
        }
        Color dye = AttireForge.dye(args.length > 4 ? ItemStack.of(
                java.util.Objects.requireNonNullElse(Material.matchMaterial(args[4] + "_dye"), Material.STONE))
                : ItemStack.of(Material.RED_DYE));
        if (what.equals("horse")) {
            ItemStack armor = dye == null ? null
                    : args.length > 3 ? forge.made(attire, args[3], Attire.Piece.BODY, dye) : forge.trophy(attire);
            if (armor == null) {
                player.sendMessage("§c素材か染料の名前が違います。鎖の馬鎧はありません（例: /raid attire horse weaver netherite red）");
                return;
            }
            Location at = player.getLocation();
            at.setPitch(0);
            at.getWorld().spawn(at, org.bukkit.entity.Horse.class, horse -> {
                horse.setAdult();
                horse.setTamed(true);
                horse.setOwner(player);
                horse.getInventory().setSaddle(new ItemStack(Material.SADDLE));
                horse.getInventory().setArmor(armor);
            });
            player.sendMessage("§6" + attire.title() + "§rの馬鎧を着た馬です");
            return;
        }
        ItemStack[] suit = dye == null ? null
                : forge.suit(attire, args.length > 3 ? args[3] : "netherite", dye);
        if (suit == null) {
            player.sendMessage("§c素材か染料の名前が違います（例: /raid attire wear weaver netherite red）");
            return;
        }
        org.bukkit.inventory.EntityEquipment body = player.getEquipment();
        if (what.equals("stand")) {
            Location at = player.getLocation();
            at.setPitch(0);
            body = at.getWorld().spawn(at, org.bukkit.entity.ArmorStand.class,
                    stand -> stand.setArms(true)).getEquipment();
        } else {
            undress(player);
        }
        body.setHelmet(suit[0]);
        body.setChestplate(suit[1]);
        body.setLeggings(suit[2]);
        body.setBoots(suit[3]);
        player.sendMessage("§6" + attire.title() + "§rの外装です");
    }

    /** パックが届いた人がいれば、これから出す個体は描いたモデルにする。戦闘中は変えない。 */
    void useAuthoredModels() {
        if (active.isEmpty()) {
            KnightDefinition.useAuthoredModels(true);
            HollowGuardDefinition.useAuthoredModels(true);
            MadKingDefinition.useAuthoredModels(true);
            PilgrimDefinition.useAuthoredModels(true);
            WeaverDefinition.useAuthoredModels(true);
            AttendantDefinition.useAuthoredModels(true);
        }
    }

    /**
     * 見た目の方式を切り替える。全個体を1つのスイッチで揃える。
     *
     * <p>骨格は個体を作るときに組むため、<b>出し直さないと反映されない</b>。
     * 塗り直した絵を見るための道具なので、出ている個体はその場で作り直す。
     */
    private void switchModels(Player player, boolean authored) {
        if (KnightDefinition.authoredModels() == authored) {
            player.sendMessage("すでに"
                    + (authored ? "描いたモデル" : "バニラの素材") + "です");
            return;
        }
        KnightDefinition.useAuthoredModels(authored);
        HollowGuardDefinition.useAuthoredModels(authored);
        MadKingDefinition.useAuthoredModels(authored);
        PilgrimDefinition.useAuthoredModels(authored);
        WeaverDefinition.useAuthoredModels(authored);
        AttendantDefinition.useAuthoredModels(authored);
        int reborn = 0;
        List<Location> knightPlaces = new ArrayList<>();
        List<Location> hollowPlaces = new ArrayList<>();
        List<Location> kingPlaces = new ArrayList<>();
        List<Location> pilgrimPlaces = new ArrayList<>();
        List<Location> weaverPlaces = new ArrayList<>();
        List<Location> attendantPlaces = new ArrayList<>();
        for (RaidBoss boss : active) {
            if (boss instanceof KnightBoss knight) {
                knightPlaces.add(knight.location());
            } else if (boss instanceof HollowGuardBoss hollowGuard) {
                hollowPlaces.add(hollowGuard.location());
            } else if (boss instanceof MadKingBoss king) {
                kingPlaces.add(king.stageCenter());
            } else if (boss instanceof PilgrimBoss pilgrim) {
                pilgrimPlaces.add(pilgrim.stageCenter());
            } else if (boss instanceof WeaverBoss weaver) {
                weaverPlaces.add(weaver.stageCenter());
            } else if (boss instanceof AttendantBoss attendant) {
                attendantPlaces.add(attendant.stageCenter());
            }
        }
        active.removeIf(boss -> {
            if (boss instanceof RaidBossBase) {
                boss.despawn();
                return true;
            }
            return false;
        });
        for (Location place : knightPlaces) {
            KnightBoss boss = new KnightBoss(this, place);
            boss.spawn();
            active.add(boss);
            reborn++;
        }
        for (Location place : hollowPlaces) {
            HollowGuardBoss boss = new HollowGuardBoss(this, place);
            boss.spawn();
            active.add(boss);
            reborn++;
        }
        for (Location place : kingPlaces) {
            MadKingBoss boss = new MadKingBoss(this, place);
            boss.spawn();
            active.add(boss);
            reborn++;
        }
        for (Location place : pilgrimPlaces) {
            PilgrimBoss boss = new PilgrimBoss(this, place);
            boss.spawn();
            active.add(boss);
            reborn++;
        }
        for (Location place : weaverPlaces) {
            WeaverBoss boss = new WeaverBoss(this, place);
            boss.spawn();
            active.add(boss);
            reborn++;
        }
        for (Location place : attendantPlaces) {
            AttendantBoss boss = new AttendantBoss(this, place);
            boss.spawn();
            active.add(boss);
            reborn++;
        }
        player.sendMessage("見た目を"
                + (authored ? "描いたモデル" : "バニラの素材") + "に切り替えました"
                + (reborn > 0 ? "（" + reborn + " 体を出し直しました）" : ""));
        if (authored) {
            player.sendMessage("§7絵を塗り直したら F3+T でリソースパックを読み直し、"
                    + "このコマンドをもう一度実行すると反映されます");
        }
    }

    /**
     * ドロップを配る（§12.4）。
     *
     * <p><b>確定贈与である。</b>資格のある者には必ず全種が渡る。持ち物が満杯なら足元へ落とす。
     * 資格は「体力の 1/(参加人数×1.5) 以上を削ったか」で、生死は問わない（§12.5）。
     *
     * <p><b>報酬は1日1回まで</b>（§12.1、ユーザーへ確認して決定）。開催枠（ソロを除く）の
     * 個体に限り、その日すでに報酬を受け取った者は資格を満たしても対象から外す
     * ——2回目の参加（1日2回まで許される）は討伐できても、報酬は渡らない。
     */
    private void grantDrops(RaidBoss boss) {
        boolean dailyLimited = host.isSlotSessionBoss(boss);
        int day = host.sessionDay();
        List<java.util.UUID> rewarded = boss.rewarded();
        List<java.util.UUID> granted = new ArrayList<>();
        for (java.util.UUID id : rewarded) {
            if (dailyLimited && !host.dailyEntry().canClaimReward(day, id.toString())) {
                Player already = getServer().getPlayer(id);
                if (already != null) {
                    already.sendMessage("§7本日はすでに報酬を受け取り済みのため、今回の討伐に報酬はありません");
                }
                continue;
            }
            granted.add(id);
        }
        if (granted.isEmpty()) {
            getServer().broadcastMessage(rewarded.isEmpty()
                    ? "§7ドロップの条件（" + String.format("%.0f", boss.rewardThreshold())
                            + " ダメージ）を満たした者がいませんでした"
                    : "§7ドロップの条件を満たした者はいましたが、全員すでに本日の報酬を受け取り済みでした");
            return;
        }
        for (java.util.UUID id : granted) {
            Player player = getServer().getPlayer(id);
            if (player == null) {
                // 離脱した者へは渡せない。取り置きは永続化の話になるため、いまは記録だけ
                getLogger().info("ドロップの受け取り手が不在: " + id);
                continue;
            }
            List<String> got = new ArrayList<>();
            for (var grant : RaidDrop.roll(random, boss.speciesId())) {
                RaidLoot.give(player, forge.trophy(RaidLoot.build(grant, boss.speciesId(), this)));
                got.add(grant.displayName()
                        + (grant.amount() > 1 ? " ×" + grant.amount() : ""));
            }
            player.sendMessage("§6討伐報酬 §7— " + String.join("§7 / §6", got));
            player.sendMessage(String.format("§7与えたダメージ %.0f（条件 %.0f）",
                    boss.dealtBy(id), boss.rewardThreshold()));
            if (dailyLimited) {
                host.dailyEntry().claimReward(day, id.toString());
            }
        }
        getServer().broadcastMessage("§7ドロップを " + granted.size() + " 名へ配りました");
    }

    /**
     * 複製できない品を守る（§12.4）。
     *
     * <p>鍛治型は<b>複製できないことがドロップの価値の根拠</b>である。バニラの鍛治型は
     * 作業台で複製できるため、付け札の付いた品が材料に入っている作業を成立させない。
     */
    @EventHandler(priority = EventPriority.HIGH)
    public void onPrepareCraft(PrepareItemCraftEvent event) {
        for (ItemStack item : event.getInventory().getMatrix()) {
            String id = RaidLoot.idOf(item, this);
            if (id != null && !RaidDrop.copyable(id)) {
                event.getInventory().setResult(null);
                return;
            }
        }
    }

    /** 討伐のあとの帰り道。 */
    RaidReturn homecoming() {
        return homecoming;
    }

    /** 狂王が置くブロックの台帳。 */
    FieldBlocks fieldBlocks() {
        return fieldBlocks;
    }

    /**
     * 出した個体を預かる。開催の進行（{@link RaidHost}）から呼ぶ。
     *
     * <p>被弾の処理と片付けは {@code active} を見て回すため、どこで出した個体も
     * ここへ入れる必要がある。
     */
    void adopt(RaidBoss boss) {
        active.add(boss);
    }

    /** {@code /raid spawn} の前に、会場なら最初の姿へ戻す。ふつうのワールドには触らない。 */
    private void clearArena(Player player) {
        if (!RaidArena.isArena(player.getLocation())) {
            return;
        }
        if (host.fighting()) {
            player.sendMessage("§7開催中のため、会場は初期化せずに出します");
            return;
        }
        homecoming.cancel();
        ArenaField.Report report = prepareField(player.getWorld(), 0);
        player.sendMessage(report.clean() ? "§7会場は最初の姿のままです"
                : "§7会場を初期化しました（" + report + "）");
    }

    /**
     * 会場を最初の姿へ戻す（§12.1）。個体を出す前に必ず通す。
     *
     * <p>会場に残っている前の個体も片付ける。
     *
     * @param spare これより新しい落下物は残す（tick）
     */
    ArenaField.Report prepareField(World world, int spare) {
        for (RaidBoss boss : List.copyOf(active)) {
            if (boss instanceof RaidBossBase base && world.equals(base.location().getWorld())) {
                retire(boss);
            }
        }
        fieldBlocks.restore(world);
        ArenaField.Report report = arenaField.reset(world, spare);
        if (!report.clean()) {
            getLogger().info("会場を初期化しました（" + report + "）");
        }
        return report;
    }

    /** 個体を片付ける。討伐以外の終わり方（時間切れ・全滅）で使う。 */
    void retire(RaidBoss boss) {
        boss.despawn();
        active.remove(boss);
    }

    /** 動いている jar の日時。実機の症状と手元の修正を突き合わせるために出す。 */
    private String jarStamp() {
        try {
            return new java.text.SimpleDateFormat("MM/dd HH:mm:ss")
                    .format(new java.util.Date(getFile().lastModified()));
        } catch (RuntimeException failed) {
            return "不明";
        }
    }

    private int despawnAll() {
        int count = active.size() + (calibration.isEmpty() ? 0 : 1);
        active.forEach(RaidBoss::despawn);
        active.clear();
        launchPoints.clear();
        clearCalibration();
        return count;
    }

    private void clearCalibration() {
        calibration.forEach(Entity::remove);
        calibration.clear();
    }

    private static String format(Location at) {
        return String.format("%.1f, %.1f, %.1f", at.getX(), at.getY(), at.getZ());
    }

    /**
     * 体力を元に戻す（検証用の {@code /raid god}）。
     *
     * <p>死ぬ一撃は威力を 0 にし、それ以外は通したうえで次tickに戻す。
     * <b>減らないのは体力だけ</b>であり、ノックバックも演出も個体側の記録もそのまま通る。
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)
                || !unkillable.contains(player.getUniqueId())) {
            return;
        }
        double before = player.getHealth();
        if (event.getFinalDamage() >= before) {
            event.setDamage(0);   // この一撃では死なせない
        }
        // 体力の巻き戻しは次tick。この場で戻すとダメージの適用前になる
        getServer().getScheduler().runTask(this, () -> {
            if (player.isOnline() && !player.isDead() && player.getHealth() < before) {
                player.setHealth(before);
            }
        });
    }

    /** プレイヤーが放った飛び道具の発射地点を覚える。 */
    @EventHandler
    public void onLaunch(ProjectileLaunchEvent event) {
        if (active.isEmpty()) {
            return;
        }
        ProjectileSource source = event.getEntity().getShooter();
        if (source instanceof Player shooter) {
            launchPoints.put(event.getEntity().getUniqueId(), shooter.getLocation().clone());
        }
    }

    /**
     * 地面に着弾した飛び道具の記録を捨てる。外れた矢の分を溜め込まないため。
     *
     * <p><b>実体に当たった場合は消さない。</b>この事象はダメージ事象より先に起きるため、
     * ここで消すと発射地点が失われ、着弾位置（＝個体の近く）で判定してしまう。
     * 外から撃った矢がすべて通ることになる。実体に当たった分はダメージ側で消す。
     */
    @EventHandler
    public void onProjectileHit(ProjectileHitEvent event) {
        if (event.getHitEntity() == null) {
            launchPoints.remove(event.getEntity().getUniqueId());
        }
    }

    /**
     * 部位への攻撃を個体へ伝える。
     *
     * <p>近接は殴った位置、飛び道具は<b>発射地点</b>を「放たれた位置」として渡す。
     */
    @EventHandler
    public void onHit(EntityDamageByEntityEvent event) {
        Entity damager = event.getDamager();
        Player attacker;
        Location origin;
        boolean ranged;

        Material weapon;

        if (damager instanceof Player player) {
            attacker = player;
            origin = player.getLocation();
            ranged = false;
            weapon = player.getInventory().getItemInMainHand().getType();
        } else if (damager instanceof Projectile projectile
                && projectile.getShooter() instanceof Player shooter) {
            attacker = shooter;
            origin = launchPoints.getOrDefault(projectile.getUniqueId(),
                    projectile.getLocation());
            ranged = true;
            // 投げたトライデントは手に残らない。飛んでいる本体で見る
            weapon = damager instanceof Trident ? Material.TRIDENT : Material.AIR;
        } else {
            return;
        }

        for (RaidBoss boss : new ArrayList<>(active)) {
            if (boss.handleHit(event.getEntity().getUniqueId(), attacker, origin, ranged,
                    weapon)) {
                event.setCancelled(true); // ダメージは個体側で処理する
                launchPoints.remove(damager.getUniqueId());
                if (boss.isDead()) {
                    boss.playDefeat();
                    grantDrops(boss);
                    Location fallen = boss instanceof RaidBossBase base ? base.location() : attacker.getLocation();
                    boss.despawn();
                    active.remove(boss);
                    getServer().broadcastMessage("個体を討伐しました");
                    homecoming.begin(fallen);
                }
                return;
            }
        }
    }
}
