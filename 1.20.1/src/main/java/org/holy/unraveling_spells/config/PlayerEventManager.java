package org.holy.unraveling_spells.config;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import net.minecraft.ResourceLocationException;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.ForgeRegistries;
import org.holy.unraveling_spells.Unraveling_spells;
import org.holy.unraveling_spells.capability.PlayerSchoolProvider;
import org.holy.unraveling_spells.capability.PlayerSpellProvider;
import org.holy.unraveling_spells.network.ModMessages;
import org.holy.unraveling_spells.network.packet.SchoolS2CPacket;
import org.holy.unraveling_spells.network.packet.SpellS2CPacket;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Loads and executes server-side progression rules from config/unraveling_spells/events.json. */
public final class PlayerEventManager {
    private static final String FIRED_EVENTS_TAG = Unraveling_spells.MODID + ":fired_player_events";
    private static final Path CONFIG_PATH = FMLPaths.CONFIGDIR.get().resolve("unraveling_spells").resolve("events.json");
    private static final Path GUIDE_PATH = CONFIG_PATH.resolveSibling("events_guide.txt");
    private static final SchoolGroupManager SCHOOL_GROUPS = new SchoolGroupManager();
    private static List<EventRule> rules = List.of();

    private PlayerEventManager() {}

    public static void load() {
        try {
            Files.createDirectories(CONFIG_PATH.getParent());
            if (Files.notExists(CONFIG_PATH)) {
                Files.writeString(CONFIG_PATH, defaultConfig());
            }
            if (Files.notExists(GUIDE_PATH)) {
                Files.writeString(GUIDE_PATH, guideText());
            }

            try (var reader = Files.newBufferedReader(CONFIG_PATH)) {
                JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
                JsonArray eventArray = root.has("events") ? root.getAsJsonArray("events") : new JsonArray();
                List<EventRule> loaded = new ArrayList<>();

                for (int index = 0; index < eventArray.size(); index++) {
                    try {
                        loaded.add(parseRule(eventArray.get(index).getAsJsonObject(), index));
                    } catch (RuntimeException exception) {
                        Unraveling_spells.LOGGER.warn("Skipping invalid event at index {} in {}: {}", index, CONFIG_PATH, exception.getMessage());
                    }
                }
                rules = List.copyOf(loaded);
                Unraveling_spells.LOGGER.info("Loaded {} player event rules from {}", rules.size(), CONFIG_PATH);
            }
        } catch (IOException | JsonParseException | IllegalStateException exception) {
            rules = List.of();
            Unraveling_spells.LOGGER.error("Failed to load player event rules from {}: {}", CONFIG_PATH, exception.getMessage());
        }
    }

    public static void onAdvancement(ServerPlayer player, ResourceLocation advancementId) {
        dispatch(player, TriggerType.ADVANCEMENT, advancementId, ItemStack.EMPTY);
    }

    public static void onItemObtained(ServerPlayer player, ItemStack stack) {
        if (!stack.isEmpty()) {
            dispatch(player, TriggerType.ITEM, ForgeRegistries.ITEMS.getKey(stack.getItem()), stack);
        }
    }

    private static void dispatch(ServerPlayer player, TriggerType type, ResourceLocation triggerId, ItemStack stack) {
        if (triggerId == null || rules.isEmpty()) return;

        boolean schoolsChanged = false;
        boolean spellsChanged = false;
        CompoundTag fired = player.getPersistentData().getCompound(FIRED_EVENTS_TAG);

        for (EventRule rule : rules) {
            if (rule.triggerType != type || !rule.triggerId.equals(triggerId)) continue;
            if (type == TriggerType.ITEM && stack.getCount() < rule.requiredCount) continue;
            if (rule.once && fired.getBoolean(rule.id)) continue;

            for (EventAction action : rule.actions) {
                if (action.target == Target.SPELL) {
                    if (applySpellAction(player, action)) spellsChanged = true;
                } else if (applySchoolAction(player, action)) {
                    schoolsChanged = true;
                }
            }

            if (rule.once) fired.putBoolean(rule.id, true);
            sendConfiguredMessage(player, rule, triggerId);
        }

        if (!fired.isEmpty()) {
            player.getPersistentData().put(FIRED_EVENTS_TAG, fired);
        }
        if (schoolsChanged) {
            player.getCapability(PlayerSchoolProvider.PLAYER_SCHOOL).ifPresent(data ->
                    ModMessages.sendToPlayer(new SchoolS2CPacket(new ArrayList<>(data.getSchools())), player));
        }
        if (spellsChanged) {
            player.getCapability(PlayerSpellProvider.PLAYER_SPELL).ifPresent(data ->
                    ModMessages.sendToPlayer(new SpellS2CPacket(new LinkedHashMap<>(data.getLearnedLevels())), player));
        }
    }

    private static void sendConfiguredMessage(ServerPlayer player, EventRule rule, ResourceLocation triggerId) {
        if (rule.message.isBlank()) return;
        String message = rule.message
                .replace("{player}", player.getGameProfile().getName())
                .replace("{event}", rule.id)
                .replace("{trigger}", triggerId.toString());
        player.sendSystemMessage(Component.literal(message));
    }

    private static boolean applySpellAction(ServerPlayer player, EventAction action) {
        if (SpellRegistry.getSpell(action.targetId) == null) {
            Unraveling_spells.LOGGER.warn("Event '{}' references unknown spell '{}'", action.eventId, action.targetId);
            return false;
        }

        return player.getCapability(PlayerSpellProvider.PLAYER_SPELL).map(data -> {
            int oldLevel = data.getLearnedLevel(action.targetId);
            if (action.operation == Operation.LEARN) {
                if (action.level > 0) data.learnLevel(action.targetId, action.level);
                else data.addSpell(action.targetId);
            } else {
                data.removeSpell(action.targetId);
            }
            return oldLevel != data.getLearnedLevel(action.targetId);
        }).orElse(false);
    }

    private static boolean applySchoolAction(ServerPlayer player, EventAction action) {
        Set<ResourceLocation> schoolIds = SCHOOL_GROUPS.containsGroup(action.targetId) ? SCHOOL_GROUPS.expandChoice(action.targetId) : Set.of(action.targetId);

        for (ResourceLocation schoolId : schoolIds) {
            if (SchoolRegistry.getSchool(schoolId) == null) {
                Unraveling_spells.LOGGER.warn("Event '{}' references unknown school '{}'", action.eventId, schoolId);
                return false;
            }
        }

        return player.getCapability(PlayerSchoolProvider.PLAYER_SCHOOL).map(data -> {
            boolean changed = false;
            for (ResourceLocation schoolId : schoolIds) {
                if (action.operation == Operation.LEARN) {
                    changed |= data.getSchools().add(schoolId);
                } else {
                    changed |= data.getSchools().remove(schoolId);
                }
            }
            return changed;
        }).orElse(false);
    }

    private static EventRule parseRule(JsonObject json, int index) {
        String id = json.has("id") ? json.get("id").getAsString() : "event_" + index;
        JsonObject trigger = json.getAsJsonObject("trigger");
        TriggerType type = TriggerType.parse(trigger.get("type").getAsString());
        ResourceLocation triggerId = parseId(trigger.get("id").getAsString());
        int requiredCount = type == TriggerType.ITEM && trigger.has("count") ? Math.max(1, trigger.get("count").getAsInt()) : 1;
        boolean once = !json.has("once") || json.get("once").getAsBoolean();
        String message = json.has("message") ? json.get("message").getAsString() : "";
        JsonArray actionArray = json.getAsJsonArray("actions");

        if (actionArray == null || actionArray.isEmpty()) {
            throw new IllegalArgumentException("event has no actions");
        }

        List<EventAction> actions = new ArrayList<>();
        for (JsonElement element : actionArray) {
            JsonObject action = element.getAsJsonObject();
            Operation operation = Operation.parse(action.get("action").getAsString());
            Target target = Target.parse(action.get("target").getAsString());
            ResourceLocation targetId = parseId(action.get("id").getAsString());
            int level = action.has("level") ? action.get("level").getAsInt() : 0;

            actions.add(new EventAction(id, operation, target, targetId, level));
        }
        return new EventRule(id, type, triggerId, requiredCount, once, message, List.copyOf(actions));
    }

    private static ResourceLocation parseId(String value) {
        try {
            return ResourceLocation.parse(value);
        } catch (ResourceLocationException exception) {
            throw new IllegalArgumentException("invalid resource location: " + value);
        }
    }

    private static String defaultConfig() {
        return """
                {
                  "events": []
                }
                """;
    }

    private static String guideText() {
        return """
                INSTRUCTIONS FOR USING EVENTS
                ============================
                {
                  "events": [
                    {
                      "id": "learn_fireball_after_advancement",
                      "trigger": {
                        "type": "advancement",
                        "id": "minecraft:story/mine_diamond"
                      },
                      "once": true,
                      "message": "Congratulations, {player}! Event {event} has been completed!",
                      "actions": [
                        {
                          "action": "learn",
                          "target": "spell",
                          "id": "irons_spellbooks:fireball"
                        }
                      ]
                    }
                  ]
                }
                
                ------------
                EVENT FIELDS
                ------------
                id: Unique rule ID used to remember the once flag for each player. Do not reuse IDs
                trigger: The condition that starts the rule
                once: OPTIONAL boolean; defaults to true. When true, the rule runs once per player
                      and remains marked after death and server restarts. When false, it runs every
                      time the trigger matches
                message: Optional chat message sent to the player when the rule runs. Placeholders:
                         {player} - player name; {event} - rule ID; {trigger} - trigger ID
                         Use \\n for a line break. Missing or empty means no message
                actions: Non-empty list of actions, performed in order
                
                --------
                TRIGGERS
                --------
                Advancement:
                "trigger": {
                  "type": "advancement",
                  "id": "minecraft:story/mine_diamond"
                }
                
                Use the full namespace:path ID. The trigger fires when the player earns that advancement
                
                Obtaining an item:
                "trigger": {
                  "type": "item",
                  "id": "minecraft:diamond",
                  "count": 3
                }
                
                Fires when the player picks the item up from the ground or receives it as a crafting
                result. Optional count is the minimum stack count and defaults to 1. This trigger does
                not detect /give, container contents, trades, or inventory-slot transfers
                
                -------
                ACTIONS
                -------
                Examples:
                {
                    "action": "learn",
                    "target": "school",
                    "id": "irons_spellbooks:fire"
                }
                
                {
                    "action": "forget",
                    "target": "spell",
                    "id": "irons_spellbooks:fireball"
                }
                
                If a school ID is a group ID from school_groups.json, the action applies to all schools
                in that group. With level-based spell learning enabled, learn without level fully learns
                the spell. Adding "level": 2 raises the player's learned level to at least 2, capped at
                the spell's maximum. The level field is unnecessary in normal mode
                
                An event can contain multiple actions. Unknown IDs are skipped and logged, an invalid
                event is skipped while the remaining rules continue loading
                """;
    }

    private enum TriggerType {
        ADVANCEMENT, ITEM;
        static TriggerType parse(String value) {
            return switch (value.toLowerCase()) {
                case "advancement", "achievement" -> ADVANCEMENT;
                case "item" -> ITEM;
                default -> throw new IllegalArgumentException("unknown trigger type: " + value);
            };
        }
    }

    private enum Operation {
        LEARN, FORGET;
        static Operation parse(String value) {
            return switch (value.toLowerCase()) {
                case "learn" -> LEARN;
                case "forget", "remove" -> FORGET;
                default -> throw new IllegalArgumentException("unknown action: " + value);
            };
        }
    }

    private enum Target {
        SCHOOL, SPELL;
        static Target parse(String value) {
            return switch (value.toLowerCase()) {
                case "school" -> SCHOOL;
                case "spell" -> SPELL;
                default -> throw new IllegalArgumentException("unknown target: " + value);
            };
        }
    }

    private record EventRule(String id, TriggerType triggerType, ResourceLocation triggerId,
                             int requiredCount, boolean once, String message, List<EventAction> actions) {}

    private record EventAction(String eventId, Operation operation, Target target, ResourceLocation targetId, int level) {}
}
