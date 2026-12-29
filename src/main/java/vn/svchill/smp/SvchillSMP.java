package vn.svchill.smp;

import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.command.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.*;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.*;

public final class SvchillSMP extends JavaPlugin implements Listener, CommandExecutor {
    private NamespacedKey gunKey;
    private final Map<UUID, Set<UUID>> packs = new HashMap<>();
    private final Map<UUID, Long> cooldowns = new HashMap<>();
    private final Map<UUID, UUID> shots = new HashMap<>();
    private final Map<UUID, Long> shotStarts = new HashMap<>();
    private final Set<UUID> packStarted = new HashSet<>();

    private enum Menu { MAIN, RECIPE }
    private static final class Holder implements InventoryHolder {
        final Menu menu;
        Holder(Menu menu) { this.menu = menu; }
        @Override public Inventory getInventory() { return null; }
    }

    @Override public void onEnable() {
        gunKey = new NamespacedKey(this, "dog_gun");
        getServer().getPluginManager().registerEvents(this, this);
        PluginCommand command = getCommand("vkht");
        if (command != null) command.setExecutor(this);
        getLogger().info("SvchillSMP VKHT enabled.");
    }

    private ItemStack makeItem(Material material, String name, String... lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(name);
        meta.setLore(Arrays.asList(lore));
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack dogGun() {
        ItemStack item = makeItem(Material.CROSSBOW, "§cSúng Thần Khuyển",
                "§7Chuột phải để bắn sói theo hướng ngắm.",
                "§7Tầm bắn: §f25 block",
                "§7Mỗi phát: §f10 sói");
        ItemMeta meta = item.getItemMeta();
        meta.getPersistentDataContainer().set(gunKey, PersistentDataType.BYTE, (byte) 1);
        item.setItemMeta(meta);
        return item;
    }

    private boolean isDogGun(ItemStack item) {
        return item != null && item.getType() == Material.CROSSBOW && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer().has(gunKey, PersistentDataType.BYTE);
    }

    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage("Lenh nay chi dung trong game.");
            return true;
        }
        if (args.length > 0 && args[0].equalsIgnoreCase("givegun")) {
            if (!player.isOp() && !player.hasPermission("svchill.admin")) {
                player.sendMessage("§cBạn không có quyền dùng lệnh này.");
                return true;
            }
            player.getInventory().addItem(dogGun());
            player.sendMessage("§aĐã nhận Súng Thần Khuyển thử nghiệm.");
            return true;
        }
        openMain(player);
        return true;
    }

    private void openMain(Player player) {
        Inventory inv = Bukkit.createInventory(new Holder(Menu.MAIN), 27, "§8Vũ Khí Huyền Thoại");
        inv.setItem(10, makeItem(Material.CROSSBOW, "§cSúng Thần Khuyển", "§7Bấm để xem công thức và thông tin"));
        inv.setItem(11, makeItem(Material.NETHERITE_SWORD, "§cĐại Kiếm Cuồng Nộ", "§7Đang hoàn thiện"));
        inv.setItem(12, makeItem(Material.STICK, "§5Gậy Triệu Hồi Warden", "§7Đang hoàn thiện"));
        inv.setItem(13, makeItem(Material.TRIDENT, "§bThương Thiên Lôi", "§7Đang hoàn thiện"));
        inv.setItem(14, makeItem(Material.IRON_CHESTPLATE, "§fGiáp Thần Vệ", "§7Đang hoàn thiện"));
        inv.setItem(15, makeItem(Material.ELYTRA, "§5Cánh Thiên Ma", "§7Đang hoàn thiện"));
        inv.setItem(16, makeItem(Material.NETHERITE_CHESTPLATE, "§4Giáp Hắc Long Cổ Đại", "§7Đang hoàn thiện"));
        inv.setItem(19, makeItem(Material.IRON_SWORD, "§dKiếm Của Quỷ", "§7Đang hoàn thiện"));
        inv.setItem(22, makeItem(Material.BARRIER, "§cĐóng"));
        player.openInventory(inv);
    }

    private void openRecipe(Player player) {
        Inventory inv = Bukkit.createInventory(new Holder(Menu.RECIPE), 27, "§8Súng Thần Khuyển");
        inv.setItem(4, makeItem(Material.CROSSBOW, "§cSúng Thần Khuyển",
                "§7Công thức:",
                "§f2 Block Netherite",
                "§f1 Nỏ",
                "§f2 Nether Star",
                "§f4 Kim cương",
                "§f2 Block Emerald",
                "§eKỹ năng: bắn tối đa 25 block, gọi 10 sói."));
        inv.setItem(22, makeItem(Material.ARROW, "§eQuay lại"));
        player.openInventory(inv);
    }

    @EventHandler public void onMenuClick(org.bukkit.event.inventory.InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)
                || !(event.getInventory().getHolder() instanceof Holder holder)) return;
        event.setCancelled(true);
        int slot = event.getRawSlot();
        if (holder.menu == Menu.MAIN) {
            if (slot == 10) openRecipe(player);
            else if (slot == 22) player.closeInventory();
        } else if (holder.menu == Menu.RECIPE && slot == 22) openMain(player);
    }

    @EventHandler public void onUse(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (event.getAction() != org.bukkit.event.block.Action.RIGHT_CLICK_AIR
                && event.getAction() != org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK) return;
        Player player = event.getPlayer();
        if (!isDogGun(player.getInventory().getItemInMainHand())) return;
        event.setCancelled(true);
        fireDogGun(player);
    }

    private void fireDogGun(Player player) {
        UUID owner = player.getUniqueId();
        Set<UUID> active = packs.computeIfAbsent(owner, k -> new HashSet<>());
        active.removeIf(id -> {
            Entity entity = Bukkit.getEntity(id);
            return entity == null || !entity.isValid() || entity.isDead();
        });
        if (active.isEmpty() && packStarted.contains(owner)) {
            packStarted.remove(owner);
            cooldowns.putIfAbsent(owner, System.currentTimeMillis() + 45_000L);
        }
        Long until = cooldowns.get(owner);
        if (active.isEmpty() && until != null && until > System.currentTimeMillis()) {
            long seconds = (until - System.currentTimeMillis() + 999) / 1000;
            player.sendMessage("§cSúng đang hồi chiêu: " + seconds + " giây.");
            return;
        }
        if (until != null && until <= System.currentTimeMillis()) cooldowns.remove(owner);
        if (active.size() >= 20) {
            player.sendMessage("§cĐã đạt giới hạn 20 sói.");
            return;
        }
        Snowball projectile = player.launchProjectile(Snowball.class);
        projectile.setVelocity(player.getEyeLocation().getDirection().normalize().multiply(2.2));
        projectile.setShooter(player);
        shots.put(projectile.getUniqueId(), owner);
        shotStarts.put(projectile.getUniqueId(), System.currentTimeMillis());
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_CROSSBOW_SHOOT, 1f, 0.8f);
        new BukkitRunnable() {
            @Override public void run() {
                if (!projectile.isValid() || projectile.isDead()) { cancel(); return; }
                Long start = shotStarts.get(projectile.getUniqueId());
                if (start == null || projectile.getLocation().distanceSquared(player.getEyeLocation()) > 625
                        || System.currentTimeMillis() - start > 5000) {
                    shots.remove(projectile.getUniqueId());
                    shotStarts.remove(projectile.getUniqueId());
                    projectile.remove();
                    cancel();
                }
            }
        }.runTaskTimer(this, 1L, 1L);
    }

    @EventHandler public void onShotHit(ProjectileHitEvent event) {
        if (!(event.getEntity() instanceof Snowball snowball)) return;
        UUID ownerId = shots.remove(snowball.getUniqueId());
        shotStarts.remove(snowball.getUniqueId());
        if (ownerId == null) return;
        Player owner = Bukkit.getPlayer(ownerId);
        Location impact = snowball.getLocation();
        if (event.getHitEntity() instanceof LivingEntity target && (owner == null || !target.equals(owner))) {
            target.damage(2.0, owner);
        }
        spawnPack(ownerId, impact, event.getHitEntity() instanceof LivingEntity living ? living : null);
        if (owner != null) owner.getWorld().playSound(impact, Sound.ENTITY_WOLF_AMBIENT, 1f, 0.7f);
    }

    private void spawnPack(UUID ownerId, Location center, LivingEntity target) {
        Set<UUID> active = packs.computeIfAbsent(ownerId, k -> new HashSet<>());
        active.removeIf(id -> {
            Entity entity = Bukkit.getEntity(id);
            return entity == null || !entity.isValid() || entity.isDead();
        });
        int amount = Math.min(10, 20 - active.size());
        if (amount <= 0) return;
        Player owner = Bukkit.getPlayer(ownerId);
        for (int i = 0; i < amount; i++) {
            double angle = (Math.PI * 2 * i) / amount;
            Location at = center.clone().add(Math.cos(angle) * 1.8, 0, Math.sin(angle) * 1.8);
            at.setY(center.getWorld().getHighestBlockYAt(at) + 1);
            Wolf wolf = center.getWorld().spawn(at, Wolf.class);
            wolf.setTamed(true);
            if (owner != null) wolf.setOwner(owner);
            wolf.setAdult();
            wolf.setCustomName("§cThần Khuyển");
            wolf.setCustomNameVisible(false);
            wolf.getAttribute(Attribute.MAX_HEALTH).setBaseValue(100.0);
            wolf.setHealth(100.0);
            wolf.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 3600, 1, true, false));
            wolf.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 3600, 1, true, false));
            if (target != null && target.isValid() && !target.isDead()) wolf.setTarget(target);
            active.add(wolf.getUniqueId());
            UUID wolfId = wolf.getUniqueId();
            new BukkitRunnable() {
                @Override public void run() {
                    Entity entity = Bukkit.getEntity(wolfId);
                    if (entity != null) entity.remove();
                    active.remove(wolfId);
                    if (active.isEmpty() && packStarted.remove(ownerId)) {
                        cooldowns.put(ownerId, System.currentTimeMillis() + 45_000L);
                        Player p = Bukkit.getPlayer(ownerId);
                        if (p != null) p.sendMessage("§eThần Khuyển đã biến mất. Súng hồi chiêu 45 giây.");
                    }
                }
            }.runTaskLater(this, 3600L);
        }
        packStarted.add(ownerId);
        if (owner != null) owner.sendMessage("§aĐã triệu hồi " + amount + " Thần Khuyển!");
    }

    @EventHandler public void onWolfDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Wolf wolf)) return;
        if (!wolf.isTamed() || wolf.getOwner() == null) return;
        switch (event.getCause()) {
            case ENTITY_EXPLOSION, BLOCK_EXPLOSION -> event.setDamage(event.getDamage() * 0.5);
            case FALL -> event.setDamage(event.getDamage() * 0.8);
            case ENTITY_ATTACK -> event.setDamage(event.getDamage() * 0.9);
            default -> { }
        }
    }

    @EventHandler public void onWolfDeath(EntityDeathEvent event) {
        if (!(event.getEntity() instanceof Wolf wolf) || wolf.getOwner() == null) return;
        UUID ownerId = wolf.getOwner().getUniqueId();
        Set<UUID> active = packs.get(ownerId);
        if (active == null) return;
        active.remove(wolf.getUniqueId());
        if (active.isEmpty() && packStarted.remove(ownerId)) {
            cooldowns.put(ownerId, System.currentTimeMillis() + 45_000L);
            Player owner = Bukkit.getPlayer(ownerId);
            if (owner != null) owner.sendMessage("§eThần Khuyển đã biến mất. Súng hồi chiêu 45 giây.");
        }
    }
}
