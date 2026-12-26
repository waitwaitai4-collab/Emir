package ru.alphabet;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

public class Game {
    private static final int MAX_PLAYERS = 3;
    private static final String STICK = "Палка отдачи";

    private static final class Member {
        final GameType mode;
        int score;
        Member(GameType mode) { this.mode = mode; }
    }
    private enum Phase { COUNTDOWN, SPIN, RUN, PAUSE }

    private static final Map<Block, String> NAMES = new LinkedHashMap<>();
    static {
        NAMES.put(Blocks.MELON, "Арбуз");
        NAMES.put(Blocks.ANDESITE, "Андезит");
        NAMES.put(Blocks.COBBLESTONE, "Булыжник");
        NAMES.put(Blocks.BIRCH_LOG, "Берёзовое бревно");
        NAMES.put(Blocks.BIRCH_PLANKS, "Берёзовые доски");
        NAMES.put(Blocks.BIRCH_LEAVES, "Берёзовая листва");
        NAMES.put(Blocks.CRAFTING_TABLE, "Верстак");
        NAMES.put(Blocks.GRAVEL, "Гравий");
        NAMES.put(Blocks.GRANITE, "Гранит");
        NAMES.put(Blocks.CLAY, "Глина");
        NAMES.put(Blocks.DEEPSLATE, "Глубинный сланец");
        NAMES.put(Blocks.MUD, "Грязь");
        NAMES.put(Blocks.GRASS_BLOCK, "Дёрн");
        NAMES.put(Blocks.DIORITE, "Диорит");
        NAMES.put(Blocks.OAK_LOG, "Дубовое бревно");
        NAMES.put(Blocks.OAK_PLANKS, "Дубовые доски");
        NAMES.put(Blocks.OAK_LEAVES, "Дубовая листва");
        NAMES.put(Blocks.SPRUCE_LOG, "Еловое бревно");
        NAMES.put(Blocks.SPRUCE_PLANKS, "Еловые доски");
        NAMES.put(Blocks.SPRUCE_LEAVES, "Еловая листва");
        NAMES.put(Blocks.DIRT, "Земля");
        NAMES.put(Blocks.STONE, "Камень");
        NAMES.put(Blocks.RED_SAND, "Красный песок");
        NAMES.put(Blocks.STONE_BRICKS, "Каменные кирпичи");
        NAMES.put(Blocks.BRICKS, "Кирпичи");
        NAMES.put(Blocks.ICE, "Лёд");
        NAMES.put(Blocks.NETHERRACK, "Незерак");
        NAMES.put(Blocks.OBSIDIAN, "Обсидиан");
        NAMES.put(Blocks.SAND, "Песок");
        NAMES.put(Blocks.SANDSTONE, "Песчаник");
        NAMES.put(Blocks.PODZOL, "Подзол");
        NAMES.put(Blocks.SNOW_BLOCK, "Снег");
        NAMES.put(Blocks.GLASS, "Стекло");
        NAMES.put(Blocks.TUFF, "Туф");
        NAMES.put(Blocks.TERRACOTTA, "Терракота");
        NAMES.put(Blocks.WHITE_TERRACOTTA, "Белая терракота");
        NAMES.put(Blocks.ORANGE_TERRACOTTA, "Оранжевая терракота");
        NAMES.put(Blocks.YELLOW_TERRACOTTA, "Жёлтая терракота");
        NAMES.put(Blocks.RED_TERRACOTTA, "Красная терракота");
        NAMES.put(Blocks.BROWN_TERRACOTTA, "Коричневая терракота");
        NAMES.put(Blocks.LIGHT_GRAY_TERRACOTTA, "Светло-серая терракота");
    }

    private static final Map<UUID, Member> members = new LinkedHashMap<>();
    private static MinecraftServer server;
    private static Phase phase;
    private static StartPayload settings;
    private static int ticks, round;
    private static char letter;
    private static List<Character> choices = List.of();

    public static void start(ServerPlayer starter, StartPayload payload) {
        if (server != null) { starter.sendSystemMessage(Component.literal("Игра уже идёт")); return; }
        ServerLevel world = (ServerLevel) starter.level();
        server = world.getServer();
        settings = new StartPayload(Math.clamp(payload.rounds(), 1, 100),
                Math.clamp(payload.seconds(), 5, 30), payload.hint());
        List<ServerPlayer> joining = new ArrayList<>();
        joining.add(starter);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p != starter && joining.size() < MAX_PLAYERS) joining.add(p);
        }
        for (ServerPlayer p : joining) {
            members.put(p.getUUID(), new Member(p.gameMode.getGameModeForPlayer()));
            p.setGameMode(GameType.SURVIVAL);
            giveStick(p);
        }
        round = 0;
        letter = 0;
        next(Phase.COUNTDOWN, 200);
    }

    public static void tick() {
        if (server == null) return;
        if (online().isEmpty()) { stop(); return; }
        ticks--;
        // после возрождения палка выдаётся снова
        if (ticks % 20 == 0) online().forEach(p -> { if (p.isAlive()) giveStick(p); });
        if (phase == Phase.COUNTDOWN && ticks > 0 && ticks % 20 == 0) say("§eСтарт через " + ticks / 20);
        if (phase == Phase.SPIN && ticks > 0 && ticks % 4 == 0)
            bar("§b§l" + choices.get((int) (Math.random() * choices.size())));
        if (phase == Phase.RUN && ticks > 0 && ticks % 20 == 0)
            bar("§eБуква §l" + letter + "§r§e: " + ticks / 20);
        if (ticks > 0) return;

        switch (phase) {
            case COUNTDOWN -> nextRound();
            case SPIN -> {
                letter = choices.get((int) (Math.random() * choices.size()));
                say("§aВыпала буква §l" + letter + (settings.hint() ? "§r§a: " + examples() : ""));
                next(Phase.RUN, settings.seconds() * 20);
            }
            case RUN -> {
                check();
                next(Phase.PAUSE, 100);
            }
            case PAUSE -> {
                if (round >= settings.rounds()) { finish(); stop(); }
                else nextRound();
            }
        }
    }

    private static void check() {
        for (ServerPlayer p : online()) {
            if (!p.isAlive()) continue;
            ServerLevel world = (ServerLevel) p.level();
            BlockPos pos = BlockPos.containing(p.getX(), p.getY() - 0.2, p.getZ());
            if (world.isEmptyBlock(pos)) pos = pos.below();
            String name = NAMES.get(world.getBlockState(pos).getBlock());
            if (name != null && name.charAt(0) == letter) {
                members.get(p.getUUID()).score++;
                say("§a" + p.getName().getString() + " успел: " + name);
            } else {
                say("§c" + p.getName().getString() + " не успел!");
                p.kill(world);
            }
        }
    }

    private static void nextRound() {
        round++;
        say("§7Раунд " + round + " из " + settings.rounds());
        choices = new ArrayList<>(lettersNearby());
        if (choices.size() > 1) choices.remove(Character.valueOf(letter));
        next(Phase.SPIN, 40);
    }

    /** Только буквы, блоки на которые есть рядом с игроками. */
    private static List<Character> lettersNearby() {
        Set<Character> common = null;
        Set<Character> any = new TreeSet<>();
        for (ServerPlayer p : online()) {
            ServerLevel world = (ServerLevel) p.level();
            BlockPos c = p.blockPosition();
            Set<Character> found = new HashSet<>();
            for (BlockPos pos : BlockPos.betweenClosed(c.offset(-24, -8, -24), c.offset(24, 8, 24))) {
                String name = NAMES.get(world.getBlockState(pos).getBlock());
                if (name != null && world.getBlockState(pos.above()).getCollisionShape(world, pos.above()).isEmpty())
                    found.add(name.charAt(0));
            }
            any.addAll(found);
            if (common == null) common = found; else common.retainAll(found);
        }
        if (common != null && !common.isEmpty()) return new ArrayList<>(common);
        return any.isEmpty() ? List.of('Д', 'З', 'К') : new ArrayList<>(any);
    }

    private static String examples() {
        return String.join(", ", NAMES.values().stream().filter(n -> n.charAt(0) == letter).toList());
    }

    private static void finish() {
        say("§6Игра окончена!");
        for (ServerPlayer p : online())
            say("§6" + p.getName().getString() + ": " + members.get(p.getUUID()).score + " очков");
    }

    private static void next(Phase p, int duration) { phase = p; ticks = duration; }

    private static List<ServerPlayer> online() {
        List<ServerPlayer> list = new ArrayList<>();
        for (UUID id : members.keySet()) {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p != null) list.add(p);
        }
        return list;
    }

    private static boolean isStick(ItemStack s) {
        return s.is(Items.STICK) && s.getHoverName().getString().equals(STICK);
    }

    private static void giveStick(ServerPlayer p) {
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) if (isStick(inv.getItem(i))) return;
        if (isStick(p.containerMenu.getCarried())) return;
        ItemStack stick = new ItemStack(Items.STICK);
        stick.set(DataComponents.CUSTOM_NAME, Component.literal(STICK));
        stick.enchant(p.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(Enchantments.KNOCKBACK), 2);
        inv.add(stick);
    }

    private static void restore(ServerPlayer p, Member m) {
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++)
            if (isStick(inv.getItem(i))) inv.removeItemNoUpdate(i);
        p.setGameMode(m.mode);
    }

    public static void leave(ServerPlayer p) {
        Member m = members.remove(p.getUUID());
        if (m != null) restore(p, m);
    }

    public static void stop() {
        if (server == null) return;
        online().forEach(p -> restore(p, members.get(p.getUUID())));
        members.clear();
        server = null;
    }

    private static void say(String s) {
        online().forEach(p -> p.sendSystemMessage(Component.literal(s)));
    }

    private static void bar(String s) {
        online().forEach(p -> p.displayClientMessage(Component.literal(s), true));
    }
}
