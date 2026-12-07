package net.usapo.testing;

import com.google.gson.Gson;
import java.io.File;
import java.lang.annotation.Annotation;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.PortalType;
import org.bukkit.World;
import org.bukkit.block.ShulkerBox;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.command.RemoteConsoleCommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.EnchantmentStorageMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.RegisteredListener;
import org.bukkit.plugin.java.JavaPlugin;

/** Synthetic fixtures only. This JAR is never copied into the production image. */
public final class UpgradeProbe extends JavaPlugin {
    private static final UUID OWNER = UUID.fromString("5d2ae56a-a86d-4b63-9079-0a38887272be");
    private static final NamespacedKey ITEM_KEY = new NamespacedKey("upgradeprobe", "sentinel");
    private static final NamespacedKey MODE_KEY = new NamespacedKey("usapoeventbridge", "world_2_game_mode");
    private static final List<String> WORLDS = List.of("world", "world_nether", "world_the_end", "resource", "world_2_nether", "world_2_the_end");
    private int checks;
    private Plugin bridge;

    @Override public void onEnable() {
        if (!Boolean.getBoolean("usapo.upgrade-probe")) {
            getLogger().severe("REFUSED: dedicated -Dusapo.upgrade-probe=true is required; never install on production");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        bridge = getServer().getPluginManager().getPlugin("UsapoEventBridge");
        Objects.requireNonNull(getCommand("upgrade-probe")).setExecutor(this);
        getLogger().info("READY test-only upgrade probe; all player identities and items are synthetic");
    }

    @Override public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof ConsoleCommandSender || sender instanceof RemoteConsoleCommandSender) || args.length != 1) return false;
        checks = 0;
        try {
            require(bridge != null && bridge.isEnabled(), "bridge enabled");
            Files.createDirectories(getDataFolder().toPath());
            switch (args[0]) {
                case "baseline" -> baseline();
                case "verify" -> verify();
                case "runtime" -> runtime();
                case "setup" -> setup();
                case "profiles" -> { saveInventoryProfiles(items()); verifyInventoryProfiles(items()); }
                case "transport" -> transport();
                case "names" -> coreNames();
                default -> { return false; }
            }
            String result = "PROBE_PASS phase=" + args[0] + " checks=" + checks + " version=" + Bukkit.getVersion();
            getLogger().info(result);
            sender.sendMessage(result);
        } catch (Throwable error) {
            Throwable cause = error;
            while (cause.getCause() != null) cause = cause.getCause();
            String result = "PROBE_FAIL phase=" + args[0] + " checks=" + checks + " error=" + cause;
            getLogger().log(Level.SEVERE, result, error);
            sender.sendMessage(result);
        }
        return true;
    }

    private void require(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
        getLogger().info("CHECK " + (++checks) + " " + label);
    }

    private Map<String, ItemStack> items() {
        Map<String, ItemStack> result = new LinkedHashMap<>();
        for (int group = 1; group <= 2; group++) {
            String prefix = "group" + group + ".";
            ItemStack hotbar = named(Material.DIAMOND, 3 + group, "hotbar-" + group);
            result.put(prefix + "hotbar", hotbar);
            ItemStack armor = named(Material.DIAMOND_CHESTPLATE, 1, "armor-" + group);
            armor.addUnsafeEnchantment(Enchantment.PROTECTION, 4);
            damage(armor, 121 + group);
            result.put(prefix + "armor", armor);
            ItemStack offhand = named(Material.SHIELD, 1, "offhand-" + group);
            damage(offhand, 7 + group);
            result.put(prefix + "offhand", offhand);
            ItemStack book = new ItemStack(Material.ENCHANTED_BOOK);
            EnchantmentStorageMeta bookMeta = (EnchantmentStorageMeta) book.getItemMeta();
            bookMeta.addStoredEnchant(Enchantment.EFFICIENCY, 5, true);
            bookMeta.addStoredEnchant(Enchantment.MENDING, 1, true);
            bookMeta.displayName(Component.text("probe-book-" + group));
            book.setItemMeta(bookMeta);
            result.put(prefix + "ender", book);
            ItemStack box = named(Material.PURPLE_SHULKER_BOX, 1, "shulker-" + group);
            BlockStateMeta blockMeta = (BlockStateMeta) box.getItemMeta();
            ShulkerBox shulker = (ShulkerBox) blockMeta.getBlockState();
            shulker.getInventory().setItem(0, new ItemStack(Material.EMERALD, 16 + group));
            shulker.getInventory().setItem(7, book.clone());
            blockMeta.setBlockState(shulker);
            box.setItemMeta(blockMeta);
            result.put(prefix + "shulker", box);
            ItemStack tool = named(Material.NETHERITE_PICKAXE, 1, "tool-" + group);
            tool.addUnsafeEnchantment(Enchantment.EFFICIENCY, 5);
            tool.addUnsafeEnchantment(Enchantment.UNBREAKING, 3);
            damage(tool, 233 + group);
            result.put(prefix + "tool", tool);
        }
        return result;
    }

    private static ItemStack named(Material type, int amount, String sentinel) {
        ItemStack item = new ItemStack(type, amount);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text("probe-" + sentinel));
        meta.lore(List.of(Component.text("synthetic baseline"), Component.text(sentinel)));
        meta.getPersistentDataContainer().set(ITEM_KEY, PersistentDataType.STRING, sentinel);
        item.setItemMeta(meta);
        return item;
    }

    private static void damage(ItemStack item, int value) {
        Damageable meta = (Damageable) item.getItemMeta();
        meta.setDamage(value);
        item.setItemMeta(meta);
    }

    private void assertItem(ItemStack expected, ItemStack actual, String label) {
        require(actual != null && actual.getType() == expected.getType(), label + " type");
        require(actual.getAmount() == expected.getAmount(), label + " amount");
        require(actual.isSimilar(expected), label + " native metadata equality");
        ItemMeta e = expected.getItemMeta(), a = actual.getItemMeta();
        require(Objects.equals(e.displayName(), a.displayName()), label + " name");
        require(Objects.equals(e.lore(), a.lore()), label + " lore");
        require(Objects.equals(e.getPersistentDataContainer().get(ITEM_KEY, PersistentDataType.STRING),
                a.getPersistentDataContainer().get(ITEM_KEY, PersistentDataType.STRING)), label + " PDC");
        require(e.getEnchants().equals(a.getEnchants()), label + " enchantments");
        if (e instanceof Damageable ed) require(((Damageable) a).getDamage() == ed.getDamage(), label + " durability");
        if (e instanceof EnchantmentStorageMeta eb) require(((EnchantmentStorageMeta) a).getStoredEnchants().equals(eb.getStoredEnchants()), label + " stored enchants");
        if (e instanceof BlockStateMeta eb && eb.getBlockState() instanceof ShulkerBox es) {
            ShulkerBox as = (ShulkerBox) ((BlockStateMeta) a).getBlockState();
            require(Arrays.equals(es.getInventory().getContents(), as.getInventory().getContents()), label + " nested shulker contents");
        }
    }

    private void baseline() throws Exception {
        Path path = getDataFolder().toPath().resolve("baseline.yml");
        require(!Files.exists(path), "baseline cannot overwrite a prior oracle");
        Map<String, ItemStack> fixtures = items();
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("source-version", Bukkit.getVersion());
        yaml.set("schema", 1);
        for (var entry : fixtures.entrySet()) {
            yaml.set("items." + entry.getKey(), entry.getValue());
            byte[] bytes = entry.getValue().serializeAsBytes();
            Files.write(getDataFolder().toPath().resolve(entry.getKey() + ".nbt"), bytes);
            assertItem(entry.getValue(), ItemStack.deserializeBytes(bytes), "baseline byte " + entry.getKey());
        }
        yaml.save(path.toFile());
        saveInventoryProfiles(fixtures);
        Object market = repository("YamlMarketRepository", "market-baseline.yml");
        call(market, "create", uuid(1), OWNER, "Probe", 120, fixtures.get("group1.tool"));
        Object mailboxListing = call(market, "create", uuid(2), OWNER, "Probe", 240, fixtures.get("group2.shulker"));
        call(market, "returnToMailbox", call(mailboxListing, "id"), uuid(3), OWNER);
        Object quest = repository("YamlQuestRepository", "quest-baseline.yml");
        call(quest, "create", uuid(4), OWNER, "Probe", "minecraft:enchanted_book", "Probe book", fixtures.get("group1.ender"), 1, 24, fixtures.get("group1.tool"), 1000L);
        Object cancellable = call(quest, "create", uuid(5), OWNER, "Probe", "minecraft:diamond", "Diamond", new ItemStack(Material.DIAMOND), 16, 24, fixtures.get("group2.shulker"), 1000L);
        call(quest, "cancel", call(cancellable, "id"), uuid(6), OWNER);
        verify();
    }

    private void verify() throws Exception {
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(new File(getDataFolder(), "baseline.yml"));
        require(yaml.getInt("schema") == 1, "saved baseline schema");
        require(yaml.getString("source-version", "").contains("26.2"), "baseline was saved by Paper26.2");
        Map<String, ItemStack> expected = items();
        verifyInventoryProfiles(expected);
        YamlConfiguration rewritten = new YamlConfiguration();
        for (var entry : expected.entrySet()) {
            ItemStack fromYaml = yaml.getItemStack("items." + entry.getKey());
            assertItem(entry.getValue(), fromYaml, "migrated YAML " + entry.getKey());
            ItemStack fromBytes = ItemStack.deserializeBytes(Files.readAllBytes(getDataFolder().toPath().resolve(entry.getKey() + ".nbt")));
            assertItem(entry.getValue(), fromBytes, "migrated bytes " + entry.getKey());
            rewritten.set("items." + entry.getKey(), fromYaml);
            assertItem(entry.getValue(), ItemStack.deserializeBytes(fromBytes.serializeAsBytes()), "resaved bytes " + entry.getKey());
        }
        File copy = new File(getDataFolder(), "roundtrip.yml");
        rewritten.save(copy);
        YamlConfiguration reloaded = YamlConfiguration.loadConfiguration(copy);
        for (var entry : expected.entrySet()) assertItem(entry.getValue(), reloaded.getItemStack("items." + entry.getKey()), "resaved YAML " + entry.getKey());
        verifyRepositories("baseline", expected);
        for (String family : List.of("market", "quest")) {
            Files.copy(getDataFolder().toPath().resolve(family + "-baseline.yml"), getDataFolder().toPath().resolve(family + "-roundtrip.yml"), StandardCopyOption.REPLACE_EXISTING);
            Object repo = repository(family.equals("market") ? "YamlMarketRepository" : "YamlQuestRepository", family + "-roundtrip.yml");
            call(repo, "save");
        }
        verifyRepositories("roundtrip", expected);
    }

    private void verifyRepositories(String suffix, Map<String, ItemStack> expected) throws Exception {
        Object market = repository("YamlMarketRepository", "market-" + suffix + ".yml");
        Object listing = ((Optional<?>) call(market, "find", 1L)).orElseThrow();
        assertItem(expected.get("group1.tool"), (ItemStack) call(listing, "item"), "market " + suffix + " escrow");
        require(call(listing, "status").toString().equals("ACTIVE") && call(listing, "priceXp").equals(120), "market status and price preserved");
        List<?> claims = (List<?>) call(market, "pendingClaims", OWNER);
        require(claims.size() == 1, "market pending mailbox count");
        assertItem(expected.get("group2.shulker"), (ItemStack) call(claims.get(0), "item"), "market " + suffix + " mailbox");
        Object quest = repository("YamlQuestRepository", "quest-" + suffix + ".yml");
        Object open = ((Optional<?>) call(quest, "find", 1L)).orElseThrow();
        assertItem(expected.get("group1.ender"), (ItemStack) call(open, "requestedItem"), "quest " + suffix + " enchanted request");
        assertItem(expected.get("group1.tool"), (ItemStack) call(open, "reward"), "quest " + suffix + " escrow");
        require(call(open, "status").toString().equals("OPEN") && call(open, "fulfillmentHours").equals(24), "quest status and duration preserved");
        List<?> questClaims = (List<?>) call(quest, "pendingClaims", OWNER);
        require(questClaims.size() == 1, "quest pending mailbox count");
        assertItem(expected.get("group2.shulker"), (ItemStack) call(questClaims.get(0), "item"), "quest " + suffix + " mailbox");
    }

    private Object repository(String simpleName, String filename) throws Exception {
        Class<?> type = bridgeType(simpleName);
        Constructor<?> constructor = type.getDeclaredConstructor(File.class);
        constructor.setAccessible(true);
        return constructor.newInstance(new File(getDataFolder(), filename));
    }

    private Class<?> mviType(String name) throws Exception {
        return Class.forName("org.mvplugins.multiverse.inventories." + name, true,
                Objects.requireNonNull(Bukkit.getPluginManager().getPlugin("Multiverse-Inventories")).getClass().getClassLoader());
    }

    private Object inventoryProfileKey(int group) throws Exception {
        Object container = mviType("profile.key.ContainerType").getField("GROUP").get(null);
        Object survival = mviType("profile.key.ProfileTypes").getField("SURVIVAL").get(null);
        return call(mviType("profile.key.ProfileKey"), "of", container, "world_" + group + "_inventory", survival, OWNER, "UpgradeProbe");
    }

    private Object share(String name) throws Exception { return mviType("share.Sharables").getField(name).get(null); }

    private void saveInventoryProfiles(Map<String, ItemStack> fixtures) throws Exception {
        require(Bukkit.getVersion().contains("26.2"), "MVI baseline must be saved by Paper26.2");
        for (int group = 1; group <= 2; group++) require(!Files.exists(getDataFolder().toPath().resolve("mvi-group" + group + "-baseline.json")), "MVI baseline cannot overwrite prior oracle " + group);
        for (int group = 1; group <= 2; group++) {
            String prefix = "group" + group + ".";
            Object profile = call(mviType("profile.data.PlayerProfile"), "newProfile", inventoryProfileKey(group));
            ItemStack[] inventory = new ItemStack[36];
            inventory[0] = fixtures.get(prefix + "hotbar");
            inventory[1] = fixtures.get(prefix + "tool");
            inventory[35] = fixtures.get(prefix + "shulker");
            ItemStack[] armor = new ItemStack[4];
            armor[2] = fixtures.get(prefix + "armor");
            ItemStack[] ender = new ItemStack[27];
            ender[26] = fixtures.get(prefix + "ender");
            call(profile, "set", share("INVENTORY"), inventory);
            call(profile, "set", share("ARMOR"), armor);
            call(profile, "set", share("ENDER_CHEST"), ender);
            call(profile, "set", share("OFF_HAND"), fixtures.get(prefix + "offhand"));
            Object json = call(mviType("profile.PlayerProfileJsonSerializer"), "serialize", profile);
            Files.writeString(getDataFolder().toPath().resolve("mvi-group" + group + "-baseline.json"), new Gson().toJson(json));
        }
    }

    private void verifyInventoryProfiles(Map<String, ItemStack> expected) throws Exception {
        Class<?> serializer = mviType("profile.PlayerProfileJsonSerializer");
        for (int group = 1; group <= 2; group++) {
            Map<?, ?> json = new Gson().fromJson(Files.readString(getDataFolder().toPath().resolve("mvi-group" + group + "-baseline.json")), Map.class);
            Object profile = call(serializer, "deserialize", inventoryProfileKey(group), json);
            checkInventoryProfile(profile, group, expected, "migrated");
            String rewritten = new Gson().toJson(call(serializer, "serialize", profile));
            Files.writeString(getDataFolder().toPath().resolve("mvi-group" + group + "-roundtrip.json"), rewritten);
            Object reloaded = call(serializer, "deserialize", inventoryProfileKey(group), new Gson().fromJson(rewritten, Map.class));
            checkInventoryProfile(reloaded, group, expected, "resaved");
        }
    }

    private void checkInventoryProfile(Object profile, int group, Map<String, ItemStack> expected, String label) throws Exception {
        String prefix = "group" + group + ".";
        ItemStack[] inventory = (ItemStack[]) call(profile, "get", share("INVENTORY"));
        ItemStack[] armor = (ItemStack[]) call(profile, "get", share("ARMOR"));
        ItemStack[] ender = (ItemStack[]) call(profile, "get", share("ENDER_CHEST"));
        require(inventory.length == 36 && armor.length == 4 && ender.length == 27, "MVI " + label + " slot counts " + group);
        assertItem(expected.get(prefix + "hotbar"), inventory[0], "MVI " + label + " hotbar " + group);
        assertItem(expected.get(prefix + "tool"), inventory[1], "MVI " + label + " tool " + group);
        assertItem(expected.get(prefix + "shulker"), inventory[35], "MVI " + label + " last inventory slot " + group);
        assertItem(expected.get(prefix + "armor"), armor[2], "MVI " + label + " chest armor " + group);
        assertItem(expected.get(prefix + "ender"), ender[26], "MVI " + label + " last ender slot " + group);
        assertItem(expected.get(prefix + "offhand"), (ItemStack) call(profile, "get", share("OFF_HAND")), "MVI " + label + " offhand " + group);
        for (int slot = 0; slot < inventory.length; slot++) if (slot != 0 && slot != 1 && slot != 35)
            require(inventory[slot] == null || inventory[slot].getType().isAir(), "MVI empty slot preserved " + group + "/" + slot);
    }

    private static UUID uuid(int suffix) { return new UUID(0x553350524f42454cL, suffix); }

    private Class<?> bridgeType(String name) throws ClassNotFoundException {
        return Class.forName("net.usapo.eventbridge." + name, true, bridge.getClass().getClassLoader());
    }

    private static Object call(Object target, String name, Object... args) throws Exception {
        Class<?> type = target instanceof Class<?> c ? c : target.getClass();
        for (Class<?> cursor = type; cursor != null; cursor = cursor.getSuperclass()) {
            for (Method method : cursor.getDeclaredMethods()) {
                if (!method.getName().equals(name) || method.getParameterCount() != args.length) continue;
                Class<?>[] params = method.getParameterTypes();
                boolean matches = true;
                for (int i = 0; i < params.length; i++) {
                    Class<?> p = params[i];
                    if (p == int.class) p = Integer.class;
                    if (p == long.class) p = Long.class;
                    if (p == boolean.class) p = Boolean.class;
                    if (args[i] != null && !p.isInstance(args[i])) matches = false;
                }
                if (!matches) continue;
                method.setAccessible(true);
                return method.invoke(target instanceof Class<?> ? null : target, args);
            }
        }
        throw new NoSuchMethodException(type.getName() + "." + name + "/" + args.length);
    }

    private void runtime() throws Exception {
        require(Bukkit.getWorlds().size() == 6, "exactly six synthetic worlds");
        for (int index = 0; index < WORLDS.size(); index++) {
            String name = WORLDS.get(index);
            World world = Objects.requireNonNull(Bukkit.getWorld(name), name);
            World.Environment environment = index % 3 == 0 ? World.Environment.NORMAL : index % 3 == 1 ? World.Environment.NETHER : World.Environment.THE_END;
            require(world.getEnvironment() == environment, "world environment " + name);
            String key = index == 0 ? "overworld" : index == 1 ? "the_nether" : index == 2 ? "the_end" : name;
            require(world.getKey().getKey().equals(key), "world key " + name);
            FakePlayer fake = new FakePlayer(world);
            boolean restricted = (boolean) call(bridgeType("WorldEconomyPolicy"), "isRestricted", fake.player);
            require(restricted == (index >= 3), "economy group exact key " + name);
        }
        modeContracts();
        coreNames();
        worldContracts();
        gateContracts();
        for (String name : List.of("Multiverse-Core", "Multiverse-Portals", "Multiverse-NetherPortals", "Multiverse-Inventories", "ViaVersion", "Geyser-Spigot", "floodgate"))
            require(Bukkit.getPluginManager().isPluginEnabled(name), "plugin enabled " + name);
        Class<?> mvi = Bukkit.getPluginManager().getPlugin("Multiverse-Inventories").getClass();
        require(Class.forName("net.usapo.mvinv.internal.nbt.tag.CompoundTag", false, mvi.getClassLoader()) != null, "MVI isolated NBT class available");
        transport();
    }

    private void modeContracts() throws Exception {
        World worldTwo = Objects.requireNonNull(Bukkit.getWorld("resource"));
        FakePlayer fake = new FakePlayer(worldTwo);
        fake.pdc.set(MODE_KEY, PersistentDataType.STRING, "CREATIVE");
        dispatchBridge(new PlayerJoinEvent(fake.player, Component.empty()), "WorldModeMemory", "beforeJoin");
        fake.mode = GameMode.SURVIVAL;
        dispatchBridge(new PlayerJoinEvent(fake.player, Component.empty()), "WorldModeMemory", "afterJoin");
        require(fake.mode == GameMode.CREATIVE, "remembered creative restored after simulated MV enforcement");
        fake.mode = GameMode.SURVIVAL;
        dispatchBridge(new PlayerQuitEvent(fake.player, Component.empty()), "WorldModeMemory", "onQuit");
        require(fake.pdc.get(MODE_KEY, PersistentDataType.STRING).equals("SURVIVAL"), "quit saves world2 survival selection");
        for (String name : WORLDS) {
            if (name.equals("resource")) continue;
            fake.world = Bukkit.getWorld(name);
            fake.mode = GameMode.SURVIVAL;
            fake.pdc.set(MODE_KEY, PersistentDataType.STRING, "CREATIVE");
            dispatchBridge(new PlayerChangedWorldEvent(fake.player, worldTwo), "WorldModeMemory", "afterWorldChange");
            require(fake.mode == GameMode.SURVIVAL, "creative is not restored in " + name);
            require(fake.pdc.get(MODE_KEY, PersistentDataType.STRING).equals("CREATIVE"), "other world preserves remembered choice " + name);
        }
    }

    private void dispatchBridge(Event event, String listenerName, String method) throws Exception {
        List<Object> matches = new ArrayList<>();
        for (RegisteredListener listener : HandlerList.getRegisteredListeners(bridge)) {
            Object candidate = listener.getListener();
            if (candidate.getClass().getSimpleName().equals(listenerName) && !matches.contains(candidate)) matches.add(candidate);
        }
        require(matches.size() == 1, "one actual registered " + listenerName);
        call(matches.get(0), method, event);
    }

    private void transport() throws Exception {
        Plugin geyserPlugin = Bukkit.getPluginManager().getPlugin("Geyser-Spigot");
        ClassLoader loader = geyserPlugin.getClass().getClassLoader();
        Object geyser = call(Class.forName("org.geysermc.geyser.GeyserImpl", true, loader), "getInstance");
        require(!(boolean) call(geyser, "isShuttingDown"), "Geyser running");
        Object config = call(geyser, "config");
        Object javaConfig = call(config, "java");
        require(call(javaConfig, "authType").toString().equalsIgnoreCase("FLOODGATE"), "effective Floodgate authentication");
        require(call(geyser, "getCipher") != null, "Floodgate cipher initialized");
        require(call(geyser, "getWorldManager") != null, "Geyser native world manager present");
        Object nethernet = call(geyser, "getNetherNetServer");
        require(nethernet != null, "NetherNet server exists");
        Field builtinChannel = nethernet.getClass().getDeclaredField("inbuiltChannel");
        builtinChannel.setAccessible(true);
        Object channel = builtinChannel.get(nethernet);
        require(channel != null && (boolean) call(channel, "isActive"), "NetherNet builtin signaling channel active");
        Object advertised = call(nethernet, "advertised");
        require(call(advertised, "builtin") != null, "builtin signaling advertised");
        require(call(advertised, "nxs") == null, "external NXS absent");
        Class<?> registries = Class.forName("org.geysermc.geyser.registry.BlockRegistries", true, loader);
        Map<?, ?> identifiers = (Map<?, ?>) call(registries.getField("JAVA_BLOCK_STATE_IDENTIFIER_TO_ID").get(null), "get");
        Map<?, ?> overrides = (Map<?, ?>) call(registries.getField("CUSTOM_BLOCK_STATE_OVERRIDES").get(null), "get");
        List<Object> mapped = new ArrayList<>();
        for (String axis : List.of("X", "Z")) {
            Field field = bridgeType("CyanGateOverlay").getDeclaredField(axis + "_PLANE_STATE");
            field.setAccessible(true);
            Object id = identifiers.get(field.get(null));
            require(id instanceof Integer && (Integer) id >= 0, "cyan " + axis + " Java block ID registered");
            Object override = overrides.get(id);
            require(override != null, "cyan " + axis + " Bedrock override registered");
            String identifier = (String) call(call(override, "block"), "identifier");
            require(identifier.contains("cyan_portal"), "cyan " + axis + " custom block mapped");
            mapped.add(call(override, "properties"));
        }
        require(!mapped.get(0).equals(mapped.get(1)), "cyan X and Z map to distinct block states");
        getLogger().info("TRANSPORT_NOTE protocol status and authenticated clients remain separate acceptance checks");
    }

    private Object service(Plugin plugin, String className) throws Exception {
        Class<?> type = Class.forName(className, true, plugin.getClass().getClassLoader());
        return call(call(plugin, "getServiceLocator"), "getService", type, new Annotation[0]);
    }

    private Object coreApi() throws Exception {
        return call(Bukkit.getPluginManager().getPlugin("Multiverse-Core"), "getApi");
    }

    private void coreNames() throws Exception {
        Object api = coreApi();
        Object worlds = call(api, "getWorldManager");
        for (String name : WORLDS) {
            Object byWorld = call(call(worlds, "getWorld", Objects.requireNonNull(Bukkit.getWorld(name))), "get");
            require(call(call(worlds, "getWorld", name), "get") == byWorld, "Core legacy world name lookup " + name);
            require(call(call(worlds, "getWorldByNameOrAlias", name), "get") == byWorld, "Core name-or-alias lookup " + name);
        }
        for (String[] pair : List.of(new String[]{"world_1", "world"}, new String[]{"world_2", "resource"})) {
            Object expected = call(call(worlds, "getLoadedWorld", Bukkit.getWorld(pair[1])), "get");
            require(call(call(worlds, "getWorldByNameOrAlias", pair[0]), "get") == expected, "Core alias resolves " + pair[0]);
            require(call(call(worlds, "getLoadedWorldByNameOrAlias", pair[0]), "get") == expected, "Core loaded alias resolves " + pair[0]);
            Object destination = call(call(call(api, "getDestinationsProvider"), "parseDestination", "w:" + pair[0]), "getOrNull");
            require(destination != null && ((Location) call(call(destination, "getLocation", new FakePlayer(Bukkit.getWorld("world")).player), "get")).getWorld() == Bukkit.getWorld(pair[1]), "Core world destination alias " + pair[0]);
        }
    }

    /** Creates only small, explicitly synthetic frames in the two test overworlds. */
    private void setup() throws Exception {
        Plugin portals = Objects.requireNonNull(Bukkit.getPluginManager().getPlugin("Multiverse-Portals"));
        Object manager = service(portals, "org.mvplugins.multiverse.portals.utils.PortalManager");
        ClassLoader loader = portals.getClass().getClassLoader();
        Class<?> locationType = Class.forName("org.mvplugins.multiverse.portals.PortalLocation", true, loader);
        Class<?> portalType = Class.forName("org.mvplugins.multiverse.portals.MVPortal", true, loader);
        for (int index = 0; index < 2; index++) {
            String name = index == 0 ? "to_world_2" : "to_world_1";
            World world = Objects.requireNonNull(Bukkit.getWorld(index == 0 ? "world" : "resource"));
            require(call(manager, "getPortal", name) == null, "setup refuses to replace portal " + name);
            // parseLocation avoids reflecting optional WorldEdit constructors when WorldEdit is absent.
            Object location = call(locationType, "parseLocation", world.getName() + ":8,97,9:8,99,10");
            require((boolean) call(location, "isValidLocation"), "synthetic portal selection valid " + name);
            Object portal = construct(portalType, portals, name, "UpgradeProbe", location);
            require((boolean) call(manager, "addPortal", portal), "registered synthetic portal " + name);
            for (int x = 5; x <= 11; x++) for (int z = 6; z <= 13; z++) world.getBlockAt(x, 96, z).setType(Material.STONE, false);
            for (int y = 97; y <= 100; y++) for (int z = 8; z <= 11; z++)
                world.getBlockAt(8, y, z).setType(y == 100 || z == 8 || z == 11 ? Material.GLOWSTONE : Material.AIR, false);
            for (int z = 8; z <= 11; z++) world.getBlockAt(8, 96, z).setType(Material.GLOWSTONE, false);
        }
        for (String name : List.of("to_world_1", "to_world_2")) {
            Object portal = call(manager, "getPortal", name);
            require((boolean) call(call(portal, "setActionType", "multiverse-destination"), "isSuccess"), "portal action type " + name);
            String destination = name.equals("to_world_1") ? "p:to_world_2:w" : "p:to_world_1:e";
            require((boolean) call(call(portal, "setAction", destination), "isSuccess"), "portal destination " + name);
        }
        require((boolean) call(portals, "savePortalsConfig"), "synthetic portal configuration saved");
        gateContracts();
    }

    private static Object construct(Class<?> type, Object... args) throws Exception {
        for (Constructor<?> constructor : type.getDeclaredConstructors()) {
            Class<?>[] params = constructor.getParameterTypes();
            if (params.length != args.length) continue;
            boolean matches = true;
            for (int i = 0; i < args.length; i++) if (args[i] != null && !params[i].isInstance(args[i])) matches = false;
            if (matches) {
                constructor.setAccessible(true);
                return constructor.newInstance(args);
            }
        }
        throw new NoSuchMethodException("constructor " + type.getName());
    }

    private void gateContracts() throws Exception {
        Plugin portals = Objects.requireNonNull(Bukkit.getPluginManager().getPlugin("Multiverse-Portals"));
        Object manager = service(portals, "org.mvplugins.multiverse.portals.utils.PortalManager");
        for (String name : List.of("to_world_1", "to_world_2")) {
            Object portal = Objects.requireNonNull(call(manager, "getPortal", name), name);
            World source = (World) call(call(portal, "getBukkitWorld"), "get");
            Location at = new Location(source, 8.5, 97, 9.5);
            require(call(manager, "getPortal", at) == portal, "gate geometric trigger " + name);
            require(source.getBlockAt(at).getType() == Material.AIR, "gate surface is real air " + name);
            Object destination = Objects.requireNonNull(call(portal, "getDestination"));
            FakePlayer fake = new FakePlayer(source);
            Location resolved = (Location) call(call(destination, "getLocation", fake.player), "get");
            World target = Bukkit.getWorld(name.equals("to_world_1") ? "world" : "resource");
            require(resolved.getWorld() == target, "portal-to-portal resolves correct world " + name);
            float expectedYaw = name.equals("to_world_1") ? 90 : 270;
            require(Math.floorMod(Math.round(resolved.getYaw()), 360) == expectedYaw, "portal exit direction " + name);
            require((boolean) call(bridgeType("WorldTravelConfirmation"), "changesInventoryGroup", source, target), "gate changes inventory group " + name);
        }
        Object destinations = call(coreApi(), "getDestinationsProvider");
        Class<?> eventType = Class.forName("org.mvplugins.multiverse.core.event.MVTeleportDestinationEvent", true,
                Bukkit.getPluginManager().getPlugin("Multiverse-Core").getClass().getClassLoader());
        FakePlayer fake = new FakePlayer(Bukkit.getWorld("world"));
        for (String name : WORLDS) {
            Object destination = call(call(destinations, "parseDestination", "w:" + name), "getOrNull");
            require(destination != null, "world destination parses " + name);
            Event event = (Event) construct(eventType, destination, fake.player, fake.player);
            dispatchBridge(event, "MultiverseTravelGuard", "onDestinationTeleport");
            require((boolean) call(event, "isCancelled") == (Bukkit.getWorld(name).getEnvironment() != World.Environment.NORMAL), "mvtp native dimension guard " + name);
        }
    }

    private void worldContracts() throws Exception {
        Plugin mvi = Objects.requireNonNull(Bukkit.getPluginManager().getPlugin("Multiverse-Inventories"));
        YamlConfiguration groups = YamlConfiguration.loadConfiguration(new File(mvi.getDataFolder(), "groups.yml"));
        for (int group = 1; group <= 2; group++) {
            String base = "groups.world_" + group + "_inventory.";
            require(Set.copyOf(groups.getStringList(base + "worlds")).equals(Set.copyOf(WORLDS.subList((group - 1) * 3, group * 3))), "MVI exact world group " + group);
            require(groups.getStringList(base + "shares").equals(List.of("inventory")), "MVI inventory shares " + group);
        }
        YamlConfiguration config = YamlConfiguration.loadConfiguration(new File(mvi.getDataFolder(), "config.yml"));
        require(config.getBoolean("sharables.use-byte-serialization-for-inventory-data"), "MVI native byte serialization enabled");
        require(!config.getBoolean("share-handling.enable-gamemode-share-handling"), "MVI modes share same inventory group");
        require(!config.getBoolean("share-handling.enable-bypass-permissions"), "MVI bypass disabled");
        Plugin nether = Objects.requireNonNull(Bukkit.getPluginManager().getPlugin("Multiverse-NetherPortals"));
        for (int offset : List.of(0, 3)) {
            String overworld = WORLDS.get(offset), netherWorld = WORLDS.get(offset + 1), end = WORLDS.get(offset + 2);
            for (String[] edge : List.of(new String[]{overworld, netherWorld}, new String[]{netherWorld, overworld}))
                require(call(nether, "getWorldLink", edge[0], PortalType.NETHER).equals(edge[1]), "native Nether link " + edge[0] + " to " + edge[1]);
            for (String[] edge : List.of(new String[]{overworld, end}, new String[]{end, overworld}))
                require(call(nether, "getWorldLink", edge[0], PortalType.ENDER).equals(edge[1]), "native End link " + edge[0] + " to " + edge[1]);
        }
        for (int from = 0; from < WORLDS.size(); from++) for (int to = 0; to < WORLDS.size(); to++)
            require((boolean) call(bridgeType("WorldTravelConfirmation"), "changesInventoryGroup", Bukkit.getWorld(WORLDS.get(from)), Bukkit.getWorld(WORLDS.get(to))) == (from / 3 != to / 3), "confirmation group boundary " + WORLDS.get(from) + " to " + WORLDS.get(to));
    }

    private static final class FakePlayer {
        World world;
        GameMode mode = GameMode.SURVIVAL;
        PersistentDataContainer pdc = new ItemStack(Material.PAPER).getItemMeta().getPersistentDataContainer();
        Player player;
        FakePlayer(World world) {
            this.world = world;
            this.player = (Player) Proxy.newProxyInstance(Player.class.getClassLoader(), new Class<?>[]{Player.class}, (proxy, method, args) -> switch (method.getName()) {
                case "getWorld" -> this.world;
                case "getLocation" -> this.world.getSpawnLocation();
                case "getGameMode" -> mode;
                case "setGameMode" -> { mode = (GameMode) args[0]; yield null; }
                case "getPersistentDataContainer" -> pdc;
                case "getUniqueId" -> OWNER;
                case "getName" -> "UpgradeProbe";
                case "hasPlayedBefore", "isOnline", "isValid", "hasPermission", "getAllowFlight" -> true;
                case "isFlying", "isDead", "isOp" -> false;
                case "hashCode" -> System.identityHashCode(proxy);
                case "equals" -> proxy == args[0];
                case "toString" -> "SyntheticUpgradePlayer";
                default -> method.getReturnType().isPrimitive() ? primitiveDefault(method.getReturnType()) : null;
            });
        }
        private static Object primitiveDefault(Class<?> type) {
            if (type == boolean.class) return false;
            if (type == int.class) return 0;
            if (type == long.class) return 0L;
            if (type == float.class) return 0F;
            if (type == double.class) return 0D;
            if (type == short.class) return (short) 0;
            if (type == byte.class) return (byte) 0;
            if (type == char.class) return '\0';
            return null;
        }
    }
}
