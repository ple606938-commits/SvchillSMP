package vn.svchill.smp;

import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;
import java.util.*;

public final class SvchillSMP extends JavaPlugin implements Listener, CommandExecutor {
    private final Map<UUID, Long> lastMinute = new HashMap<>();
    private NamespacedKey keyType;
    private enum Menu { KEYSHOP, REWARDS, CONFIRM, SHOP, MONEY, POINTS, VKHT, VKHT_RECIPE }
    private final Map<UUID, String> pending = new HashMap<>();

    @Override public void onEnable() {
        saveDefaultConfig();
        getServer().getPluginManager().registerEvents(this, this);
        for (String c : List.of("keyshop","shop","gem","svchill","vkht")) {
            PluginCommand command = getCommand(c);
            if (command != null) command.setExecutor(this);
            else getLogger().severe("Command missing from plugin.yml: " + c);
        }
        new BukkitRunnable() { public void run() { accrue(); } }.runTaskTimer(this, 1200L, 1200L);
        getLogger().info("SvchillSMP enabled.");
    }

    private void accrue() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            long mins = getConfig().getLong("players."+p.getUniqueId()+".minute-progress", 0L) + 1L;
            addBalance(p, "gem", 1);
            if (mins >= 30) { giveKey(p, "free", 1); mins -= 30; p.sendMessage("§a+1 Free Key! (30 phút online)"); }
            getConfig().set("players."+p.getUniqueId()+".minute-progress", mins);
        }
        saveConfig();
    }
    private int balance(Player p, String type) { return getConfig().getInt("players."+p.getUniqueId()+"."+type, 0); }
    private void addBalance(Player p, String type, int amount) { getConfig().set("players."+p.getUniqueId()+"."+type, balance(p,type)+amount); }
    private boolean takeBalance(Player p, String type, int amount) { if (balance(p,type)<amount) return false; getConfig().set("players."+p.getUniqueId()+"."+type,balance(p,type)-amount); saveConfig(); return true; }
    private int keys(Player p, String type) { return getConfig().getInt("players."+p.getUniqueId()+".keys."+type,0); }
    private void giveKey(Player p,String type,int amount) { getConfig().set("players."+p.getUniqueId()+".keys."+type,keys(p,type)+amount); saveConfig(); }
    private ItemStack item(Material mat,String name,String... lore) {
        ItemStack i=new ItemStack(mat); ItemMeta m=i.getItemMeta(); m.setDisplayName(name); m.setLore(Arrays.asList(lore)); i.setItemMeta(m); return i;
    }
    private void open(Player p, Menu menu, String title, int size) { p.openInventory(Bukkit.createInventory(new Holder(menu),size,title)); }
    private static class Holder implements InventoryHolder { final Menu menu; Holder(Menu m){menu=m;} public Inventory getInventory(){return null;} }
    private void keyMenu(Player p) {
        Inventory inv=Bukkit.createInventory(new Holder(Menu.KEYSHOP),27,"§8Svchill §7| §eKey Shop");
        inv.setItem(10,item(Material.TRIPWIRE_HOOK,"§aFree Key","§7Giá: §e100 GEM","§7Đang có: §f"+keys(p,"free")));
        inv.setItem(12,item(Material.HEART_OF_THE_SEA,"§bKey 3x3","§7Giá: §e1500 GEM","§7Đang có: §f"+keys(p,"3x3")));
        inv.setItem(14,item(Material.NETHER_STAR,"§6Key Huyền Thoại","§7Giá: §e1300 GEM","§7Đang có: §f"+keys(p,"legend")));
        inv.setItem(16,item(Material.DIAMOND,"§dKey Premium","§7Giá: §e1500 GEM","§7Đang có: §f"+keys(p,"premium")));
        inv.setItem(22,item(Material.EMERALD,"§eGEM: "+balance(p,"gem")));
        p.openInventory(inv);
    }
    private void rewardMenu(Player p,String type) {
        Inventory inv=Bukkit.createInventory(new Holder(Menu.REWARDS),54,"§8Chọn phần thưởng");
        List<String> rewards=rewardIds(type);
        for(int n=0;n<rewards.size();n++){ String id=rewards.get(n); inv.setItem(n,rewardIcon(id)); }
        inv.setItem(49,item(Material.BARRIER,"§cThoát")); p.openInventory(inv);
    }
    private List<String> rewardIds(String type) {
        if(type.equals("free")) return List.of("armor","sword","trident_loyal","trident_riptide","money200k");
        if(type.equals("3x3")) return List.of("pick3","shovel3","treeaxe","sellaxe","sellchest","specialsword");
        return List.of("armor_full","sword_full","axe_full","pick_full","shovel_full","mace_full","money2m","points1k");
    }
    private ItemStack rewardIcon(String id) {
        return switch(id) {
            case "armor","armor_full" -> item(Material.NETHERITE_CHESTPLATE,"§bBộ giáp Netherite");
            case "sword","sword_full","specialsword" -> item(Material.NETHERITE_SWORD,"§bKiếm Netherite");
            case "trident_loyal","trident_riptide" -> item(Material.TRIDENT,"§bĐinh ba");
            case "money200k","money2m" -> item(Material.GOLD_INGOT,"§6Tiền");
            case "points1k" -> item(Material.AMETHYST_SHARD,"§d1000 Points");
            case "pick3","pick_full" -> item(Material.NETHERITE_PICKAXE,"§bCuốc chim");
            case "shovel3","shovel_full" -> item(Material.NETHERITE_SHOVEL,"§bXẻng");
            case "treeaxe","sellaxe","axe_full" -> item(Material.NETHERITE_AXE,"§bRìu");
            case "sellchest" -> item(Material.CHEST,"§eRương bán đồ");
            default -> item(Material.MACE,"§bChùy");
        };
    }
    private void confirm(Player p,String type,String reward) {
        pending.put(p.getUniqueId(),type+":"+reward);
        Inventory inv=Bukkit.createInventory(new Holder(Menu.CONFIRM),27,"§8Xác nhận phần thưởng");
        inv.setItem(11,item(Material.LIME_WOOL,"§aĐồng ý","§7Dùng 1 key để nhận"));
        inv.setItem(15,item(Material.RED_WOOL,"§cThoát","§7Không trừ key"));
        p.openInventory(inv);
    }
    private void grant(Player p,String reward) {
        switch(reward) {
            case "money200k" -> { addBalance(p,"money",200000); p.sendMessage("§a+200.000 Money"); }
            case "money2m" -> { addBalance(p,"money",2000000); p.sendMessage("§a+2.000.000 Money"); }
            case "points1k" -> { addBalance(p,"points",1000); p.sendMessage("§d+1.000 Points"); }
            case "trident_loyal" -> { ItemStack x=new ItemStack(Material.TRIDENT); x.addUnsafeEnchantment(Enchantment.LOYALTY,3); x.addUnsafeEnchantment(Enchantment.IMPALING,2); x.addUnsafeEnchantment(Enchantment.UNBREAKING,3); p.getInventory().addItem(x); }
            case "trident_riptide" -> { ItemStack x=new ItemStack(Material.TRIDENT); x.addUnsafeEnchantment(Enchantment.RIPTIDE,3); x.addUnsafeEnchantment(Enchantment.IMPALING,2); x.addUnsafeEnchantment(Enchantment.UNBREAKING,3); p.getInventory().addItem(x); }
            case "sword" -> { ItemStack x=new ItemStack(Material.DIAMOND_SWORD); x.addUnsafeEnchantment(Enchantment.SHARPNESS,2); x.addUnsafeEnchantment(Enchantment.UNBREAKING,3); p.getInventory().addItem(x); }
            case "armor" -> { for(Material m:List.of(Material.NETHERITE_HELMET,Material.NETHERITE_CHESTPLATE,Material.NETHERITE_LEGGINGS,Material.NETHERITE_BOOTS)) p.getInventory().addItem(new ItemStack(m)); }
            case "armor_full" -> giveFullArmor(p);
            case "sword_full" -> { ItemStack x=new ItemStack(Material.NETHERITE_SWORD); x.addUnsafeEnchantment(Enchantment.SHARPNESS,5); x.addUnsafeEnchantment(Enchantment.LOOTING,3); x.addUnsafeEnchantment(Enchantment.FIRE_ASPECT,2); x.addUnsafeEnchantment(Enchantment.KNOCKBACK,2); x.addUnsafeEnchantment(Enchantment.SWEEPING_EDGE,3); x.addUnsafeEnchantment(Enchantment.UNBREAKING,3); x.addUnsafeEnchantment(Enchantment.MENDING,1); p.getInventory().addItem(x); }
            case "axe_full","treeaxe","sellaxe" -> { ItemStack x=new ItemStack(Material.NETHERITE_AXE); x.addUnsafeEnchantment(Enchantment.EFFICIENCY,5); x.addUnsafeEnchantment(Enchantment.UNBREAKING,3); x.addUnsafeEnchantment(Enchantment.MENDING,1); p.getInventory().addItem(x); }
            case "pick3","pick_full" -> { ItemStack x=new ItemStack(Material.NETHERITE_PICKAXE); x.addUnsafeEnchantment(Enchantment.EFFICIENCY,5); x.addUnsafeEnchantment(Enchantment.FORTUNE,3); x.addUnsafeEnchantment(Enchantment.UNBREAKING,3); x.addUnsafeEnchantment(Enchantment.MENDING,1); p.getInventory().addItem(x); }
            case "shovel3","shovel_full" -> { ItemStack x=new ItemStack(Material.NETHERITE_SHOVEL); x.addUnsafeEnchantment(Enchantment.EFFICIENCY,5); x.addUnsafeEnchantment(Enchantment.UNBREAKING,3); x.addUnsafeEnchantment(Enchantment.MENDING,1); p.getInventory().addItem(x); }
            default -> p.getInventory().addItem(new ItemStack(Material.MACE));
        }
    }

    private void vkhtMenu(Player p) {
        Inventory inv=Bukkit.createInventory(new Holder(Menu.VKHT),27,"§8Vũ Khí Huyền Thoại");
        inv.setItem(10,item(Material.CROSSBOW,"§cSúng Thần Khuyển","§7Bấm để xem công thức"));
        inv.setItem(11,item(Material.NETHERITE_SWORD,"§cĐại Kiếm Cuồng Nộ","§7Bấm để xem công thức"));
        inv.setItem(12,item(Material.STICK,"§5Gậy Triệu Hồi Warden","§7Bấm để xem công thức"));
        inv.setItem(13,item(Material.TRIDENT,"§bThương Thiên Lôi","§7Bấm để xem công thức"));
        inv.setItem(14,item(Material.IRON_CHESTPLATE,"§fGiáp Thần Vệ","§7Nguyên liệu chưa chốt"));
        inv.setItem(15,item(Material.ELYTRA,"§5Cánh Thiên Ma","§7Nguyên liệu chưa chốt"));
        inv.setItem(16,item(Material.NETHERITE_CHESTPLATE,"§4Giáp Hắc Long Cổ Đại","§7Nguyên liệu chưa chốt"));
        inv.setItem(22,item(Material.BARRIER,"§cĐóng"));
        p.openInventory(inv);
    }

    private void vkhtRecipe(Player p, String id) {
        Inventory inv=Bukkit.createInventory(new Holder(Menu.VKHT_RECIPE),27,"§8Công thức VKHT");
        switch(id) {
            case "doggun" -> inv.setItem(4,item(Material.CROSSBOW,"§cSúng Thần Khuyển","§7Nguyên liệu:","§f2 Block Netherite","§f1 Nỏ","§f2 Nether Star","§f4 Kim cương","§f2 Block Emerald"));
            case "rage" -> inv.setItem(4,item(Material.NETHERITE_SWORD,"§cĐại Kiếm Cuồng Nộ","§7Nguyên liệu:","§f2 Block Netherite","§f1 Kiếm Netherite","§f2 Block Magma","§f2 Vàng thỏi","§f2 Kim cương","§f1 Ancient Debris"));
            case "warden" -> inv.setItem(4,item(Material.STICK,"§5Gậy Triệu Hồi Warden","§7Nguyên liệu:","§f2 Block Netherite","§f1 vật phẩm Warden đánh rơi","§f1 Gậy","§f2 Sculk Shrieker","§8Tên vật phẩm rơi cần xác nhận"));
            case "thunder" -> inv.setItem(4,item(Material.TRIDENT,"§bThương Thiên Lôi","§7Nguyên liệu:","§f2 Block Netherite","§f1 Đinh ba","§f1 Nether Star","§f4 Block Copper","§f2 Cột thu sét"));
            case "guardian", "wings", "dragon" -> {
                String name=id.equals("guardian")?"§fGiáp Thần Vệ":id.equals("wings")?"§5Cánh Thiên Ma":"§4Giáp Hắc Long Cổ Đại";
                inv.setItem(4,item(Material.BOOK,name,"§eNguyên liệu chưa chốt","§7Công thức sẽ hiển thị khi được thống nhất."));
            }
        }
        inv.setItem(22,item(Material.ARROW,"§eQuay lại"));
        p.openInventory(inv);
    }

    private void shopMenu(Player p) {
        Inventory inv=Bukkit.createInventory(new Holder(Menu.SHOP),27,"§8Svchill §7| §eShop");
        inv.setItem(11,item(Material.GOLD_INGOT,"§6Money Shop","§7Số dư: "+balance(p,"money")));
        inv.setItem(15,item(Material.AMETHYST_SHARD,"§dPoints Shop","§7Số dư: "+balance(p,"points")));
        p.openInventory(inv);
    }
    private void category(Player p, boolean points) {
        Inventory inv=Bukkit.createInventory(new Holder(points?Menu.POINTS:Menu.MONEY),54,points?"§8Points Shop":"§8Money Shop");
        if(points) {
            inv.setItem(11,item(Material.MACE,"§dChùy Phong Bộc I","§7250 Points"));
            inv.setItem(13,item(Material.MACE,"§dChùy Phong Bộc II","§7250 Points"));
            inv.setItem(15,item(Material.MACE,"§dChùy Phong Bộc III","§7250 Points"));
        } else {
            inv.setItem(10,item(Material.TOTEM_OF_UNDYING,"§eTotem","§7Giá cấu hình: money.totem"));
            inv.setItem(12,item(Material.NETHERITE_CHESTPLATE,"§bGiáp Netherite","§7Giá cấu hình: money.armor"));
            inv.setItem(14,item(Material.NETHERITE_SWORD,"§bKiếm Netherite","§7Giá cấu hình: money.sword"));
            inv.setItem(16,item(Material.MACE,"§bChùy","§7Giá cấu hình: money.mace"));
        }
        p.openInventory(inv);
    }
    @Override public boolean onCommand(CommandSender s,Command c,String label,String[] a) {
        if(c.getName().equalsIgnoreCase("svchill")) { if(s.hasPermission("svchill.admin")){reloadConfig();s.sendMessage("§aĐã reload.");} return true; }
        if(!(s instanceof Player p)) return true;
        switch(c.getName().toLowerCase()) {
            case "keyshop" -> keyMenu(p);
            case "shop" -> shopMenu(p);
            case "gem" -> p.sendMessage("§eGEM: §f"+balance(p,"gem"));
            case "vkht" -> vkhtMenu(p);
        } return true;
    }
    @EventHandler public void click(InventoryClickEvent e) {
        if(!(e.getWhoClicked() instanceof Player p) || !(e.getInventory().getHolder() instanceof Holder h)) return;
        e.setCancelled(true); ItemStack clicked=e.getCurrentItem(); if(clicked==null||!clicked.hasItemMeta()) return;
        int slot=e.getRawSlot();
        if(h.menu==Menu.VKHT) {
            String id=switch(slot){case 10->"doggun";case 11->"rage";case 12->"warden";case 13->"thunder";case 14->"guardian";case 15->"wings";case 16->"dragon";default->null;};
            if(id!=null) vkhtRecipe(p,id); else if(slot==22) p.closeInventory();
        } else if(h.menu==Menu.VKHT_RECIPE) {
            if(slot==22) vkhtMenu(p);
        } else if(h.menu==Menu.KEYSHOP) {
            String type=switch(slot){case 10->"free";case 12->"3x3";case 14->"legend";case 16->"premium";default->null;};
            if(type!=null){
                if(keys(p,type)>0){activeKeyType.put(p.getUniqueId(),type);rewardMenu(p,type);}
                else {int price=type.equals("free")?100:type.equals("3x3")||type.equals("premium")?1500:1300;
                    if(takeBalance(p,"gem",price)){giveKey(p,type,1);p.sendMessage("§aĐã mua key! Bấm lại để mở key.");keyMenu(p);}
                    else p.sendMessage("§cKhông đủ GEM.");}
            }
        } else if(h.menu==Menu.REWARDS) {
            if(slot==49){keyMenu(p);return;} ItemStack chosen=e.getCurrentItem(); if(chosen!=null){String type=activeKeyType.get(p.getUniqueId()); if(type!=null){List<String> ids=rewardIds(type);int index=slot;if(index>=0&&index<ids.size())confirm(p,type,ids.get(index));}}
        } else if(h.menu==Menu.CONFIRM) {
            String value=pending.remove(p.getUniqueId()); if(slot==15){keyMenu(p);return;} if(slot==11&&value!=null){String[] parts=value.split(":",2);String type=parts[0];if(keys(p,type)>0){
                if (!hasRoomForReward(p, parts[1])) { p.sendMessage("§cTúi đồ không đủ chỗ! Hãy dọn chỗ rồi mở lại key."); keyMenu(p); return; }
                setKey(p,type,keys(p,type)-1); grant(p,parts[1]); saveConfig(); p.sendMessage("§aĐã nhận thưởng!");
            } else p.sendMessage("§cM không còn key.");
            keyMenu(p);}
        } else if(h.menu==Menu.SHOP) { if(slot==11)category(p,false); if(slot==15)category(p,true); }
        else if(h.menu==Menu.POINTS && (slot==11||slot==13||slot==15)) {
            int level = slot==11 ? 1 : slot==13 ? 2 : 3;
            if (!hasRoomForReward(p,"mace_full")) { p.sendMessage("§cTúi đồ không đủ chỗ."); return; }
            if (takeBalance(p,"points",250)) {
                ItemStack mace=new ItemStack(Material.MACE);
                ItemMeta meta=mace.getItemMeta();
                meta.setDisplayName("§dChùy Phong Bộc "+level);
                meta.setLore(List.of("§7Phong Bộc "+level,"§7Phá Giáp II","§eGiá: 250 Points"));
                mace.setItemMeta(meta);
                mace.addUnsafeEnchantment(Enchantment.WIND_BURST,level);
                mace.addUnsafeEnchantment(Enchantment.BREACH,2);
                mace.addUnsafeEnchantment(Enchantment.DENSITY,5);
                mace.addUnsafeEnchantment(Enchantment.UNBREAKING,3);
                mace.addUnsafeEnchantment(Enchantment.MENDING,1);
                p.getInventory().addItem(mace);
                p.sendMessage("§aĐã mua Chùy Phong Bộc "+level+"!");
            } else p.sendMessage("§cKhông đủ Points.");
        }
        else if(h.menu==Menu.MONEY) p.sendMessage("§eGiá shop Money sẽ cấu hình trong config.yml.");
    }
    private final Map<UUID,String> activeKeyType=new HashMap<>();


    private void giveFullArmor(Player p) {
        ItemStack helmet = new ItemStack(Material.NETHERITE_HELMET);
        helmet.addUnsafeEnchantment(Enchantment.PROTECTION,4);
        helmet.addUnsafeEnchantment(Enchantment.RESPIRATION,3);
        helmet.addUnsafeEnchantment(Enchantment.AQUA_AFFINITY,1);
        helmet.addUnsafeEnchantment(Enchantment.UNBREAKING,3);
        helmet.addUnsafeEnchantment(Enchantment.MENDING,1);
        ItemStack chest = new ItemStack(Material.NETHERITE_CHESTPLATE);
        chest.addUnsafeEnchantment(Enchantment.PROTECTION,4);
        chest.addUnsafeEnchantment(Enchantment.THORNS,3);
        chest.addUnsafeEnchantment(Enchantment.UNBREAKING,3);
        chest.addUnsafeEnchantment(Enchantment.MENDING,1);
        ItemStack legs = new ItemStack(Material.NETHERITE_LEGGINGS);
        legs.addUnsafeEnchantment(Enchantment.PROTECTION,4);
        legs.addUnsafeEnchantment(Enchantment.SWIFT_SNEAK,3);
        legs.addUnsafeEnchantment(Enchantment.THORNS,3);
        legs.addUnsafeEnchantment(Enchantment.UNBREAKING,3);
        legs.addUnsafeEnchantment(Enchantment.MENDING,1);
        ItemStack boots = new ItemStack(Material.NETHERITE_BOOTS);
        boots.addUnsafeEnchantment(Enchantment.PROTECTION,4);
        boots.addUnsafeEnchantment(Enchantment.FEATHER_FALLING,4);
        boots.addUnsafeEnchantment(Enchantment.DEPTH_STRIDER,3);
        boots.addUnsafeEnchantment(Enchantment.SOUL_SPEED,3);
        boots.addUnsafeEnchantment(Enchantment.UNBREAKING,3);
        boots.addUnsafeEnchantment(Enchantment.MENDING,1);
        p.getInventory().addItem(helmet,chest,legs,boots);
    }

    // Check capacity before consuming a key, so rewards are never lost.
    private boolean hasRoomForReward(Player p, String reward) {
        int needed = switch (reward) {
            case "armor", "armor_full" -> 4;
            case "money200k", "money2m", "points1k" -> 0;
            default -> 1;
        };
        if (needed == 0) return true;
        return p.getInventory().getStorageContents().length
                - (int) Arrays.stream(p.getInventory().getStorageContents()).filter(Objects::nonNull).count() >= needed;
    }

    private void setKey(Player p,String type,int n){getConfig().set("players."+p.getUniqueId()+".keys."+type,n);}
}
