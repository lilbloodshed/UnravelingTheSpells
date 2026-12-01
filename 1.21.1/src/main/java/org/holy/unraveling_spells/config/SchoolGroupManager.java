package org.holy.unraveling_spells.config;

import com.google.gson.*;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import net.minecraft.ResourceLocationException;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.loading.FMLPaths;
import org.holy.unraveling_spells.Unraveling_spells;

import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.util.*;

public class SchoolGroupManager {
    public record SchoolGroup(ResourceLocation id, String nameKey, Set<ResourceLocation> schools) { }

    private static final Map<ResourceLocation, SchoolGroup> GROUPS = new LinkedHashMap<>();
    private static final File CONFIG_FILE = FMLPaths.CONFIGDIR.get().resolve("unraveling_spells").resolve("school_groups.json").toFile();
    private static final File EXAMPLE_FILE = new File(CONFIG_FILE.getParentFile(), "school_groups_example.txt");

    static {
        loadConfig();
    }

    public static void loadConfig() {
        ensureConfigDirectory();
        if (!CONFIG_FILE.exists()) {
            createDefaultConfig();
            return;
        }

        if (!EXAMPLE_FILE.exists()) {
            createExampleFile();
            return;
        }

        try (FileReader reader = new FileReader(CONFIG_FILE)) {
            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
            JsonObject groupObject = root.has("groups") ? root.getAsJsonObject("groups") : new JsonObject();
            Map<ResourceLocation, SchoolGroup> loaded = new LinkedHashMap<>();
            Set<ResourceLocation> assignedSchools = new HashSet<>();

            for (Map.Entry<String, JsonElement> entry : groupObject.entrySet()) {
                ResourceLocation groupId = parseGroupId(entry.getKey());
                if (groupId == null || !entry.getValue().isJsonObject()) continue;

                JsonObject groupJson = entry.getValue().getAsJsonObject();
                String name = groupJson.has("name") ? groupJson.get("name").getAsString() : "school." + groupId.getNamespace() + "." + groupId.getPath();
                JsonArray schoolArray = groupJson.has("schools") ? groupJson.getAsJsonArray("schools") : new JsonArray();
                Set<ResourceLocation> schools = new LinkedHashSet<>();
                for (JsonElement element : schoolArray) {
                    if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isString()) {
                        ResourceLocation schoolId = parseSchoolId(element.getAsString());
                        if (schoolId != null) schools.add(schoolId);
                    }
                }

                if (schools.isEmpty() || schools.contains(groupId) || schools.stream().anyMatch(assignedSchools::contains)) {
                    Unraveling_spells.LOGGER.warn("Skipping invalid or overlapping school group: {}", groupId);
                    continue;
                }
                assignedSchools.addAll(schools);
                loaded.put(groupId, new SchoolGroup(groupId, name, Set.copyOf(schools)));
            }

            GROUPS.clear();
            GROUPS.putAll(loaded);
        } catch (IOException | JsonParseException | IllegalStateException exception) {
            Unraveling_spells.LOGGER.error("Failed to load school groups configuration: {}", exception.getMessage());
        }
    }

    private static void ensureConfigDirectory() {
        File parent = CONFIG_FILE.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            Unraveling_spells.LOGGER.error("Failed to create school groups config directory: {}", parent.getAbsolutePath());
        }
    }

    private static void createExampleFile() {
        try (FileWriter writer = new FileWriter(EXAMPLE_FILE)) {
            String exampleText =
                    "----- school_groups.json example -----\n" +
                            "Group IDs also determine the automatically searched school icon: " +
                            "textures/gui/icons/schools/<path>_school.png\n" +
                            "Use a translation key (for example school.unraveling_spells.example) or plain text for name.\n" +
                            "{\n" +
                            "  \"groups\": {\n" +
                            "    \"example\": {\n" +
                            "      \"name\": \"school.unraveling_spells.example\",\n" +
                            "      \"schools\": [\n" +
                            "        \"irons_spellbooks:fire\",\n" +
                            "        \"irons_spellbooks:lightning\"\n" +
                            "      ]\n" +
                            "    },\n" +
                            "    \"test\": {\n" +
                            "      \"name\": \"test\",\n" +
                            "      \"schools\": [\n" +
                            "        \"irons_spellbooks:nature\",\n" +
                            "        \"irons_spellbooks:ice\"\n" +
                            "      ]\n" +
                            "    }\n" +
                            "  }\n" +
                            "}";

            writer.write(exampleText);
        } catch (IOException exception) {
            Unraveling_spells.LOGGER.error("Failed to create school groups example: {}", exception.getMessage());
        }
    }

    private static void createDefaultConfig() {
        ensureConfigDirectory();
        JsonObject root = new JsonObject();
        root.add("groups", new JsonObject());

        try (FileWriter writer = new FileWriter(CONFIG_FILE)) {
            new GsonBuilder().setPrettyPrinting().create().toJson(root, writer);
        } catch (IOException exception) {
            Unraveling_spells.LOGGER.error("Failed to create school groups configuration: {}", exception.getMessage());
        }
    }

    private static ResourceLocation parseSchoolId(String value) {
        try {
            return ResourceLocation.parse(value);
        }
        catch (ResourceLocationException exception) {
            Unraveling_spells.LOGGER.warn("Invalid school id in school groups configuration: {}", value);
            return null;
        }
    }

    private static ResourceLocation parseGroupId(String value) {
        try {
            return value.contains(":") ? ResourceLocation.parse(value) : ResourceLocation.fromNamespaceAndPath(Unraveling_spells.MODID, value);
        } catch (ResourceLocationException exception) {
            Unraveling_spells.LOGGER.warn("Invalid school group id: {}", value);
            return null;
        }
    }

    public List<SchoolGroup> getGroups() { return List.copyOf(GROUPS.values()); }

    public List<ResourceLocation> getGroupIds() { return List.copyOf(GROUPS.keySet()); }

    public boolean containsGroup(ResourceLocation id) { return GROUPS.containsKey(id); }

    public SchoolGroup getGroup(ResourceLocation id) { return GROUPS.get(id); }

    public Set<ResourceLocation> getSchools(ResourceLocation id) {
        SchoolGroup group = GROUPS.get(id);
        return group == null ? Set.of() : group.schools();
    }

    public String getName(ResourceLocation id) {
        SchoolGroup group = GROUPS.get(id);
        return group == null ? id.toString() : group.nameKey();
    }

    public static Component getNameComponent(String name) {
        return name.startsWith("school.") ? Component.translatable(name) : Component.literal(name);
    }

    public List<AbstractSpell> getSpells(ResourceLocation groupId) {
        Set<ResourceLocation> schools = getSchools(groupId);
        return SpellRegistry.getEnabledSpells().stream().filter(spell -> spell.getSchoolType() != null)
                .filter(spell -> schools.contains(spell.getSchoolType().getId())).toList();
    }

    public SchoolGroup getGroupForSchool(ResourceLocation schoolId) {
        return GROUPS.values().stream().filter(group -> group.schools().contains(schoolId)).findFirst().orElse(null);
    }

    public boolean isGroupedSchool(ResourceLocation schoolId) { return getGroupForSchool(schoolId) != null; }

    public boolean isGroupLearnable(ResourceLocation id) {
        SchoolGroup group = GROUPS.get(id);
        if (group == null) return false;
        try {
            return group.schools().stream().allMatch(schoolId -> SchoolRegistry.getSchool(schoolId) != null
                    && !Configuration.isSchoolLearningDisabled(schoolId)
                    && (Configuration.isEldritchSchoolLearningEnabled()
                    || !SchoolRegistry.ELDRITCH.get().getId().equals(schoolId)));
        } catch (IllegalStateException exception) {
            return false;
        }
    }

    public List<ResourceLocation> getVisibleSchoolIds(Collection<ResourceLocation> registered) {
        List<ResourceLocation> result = new ArrayList<>();
        Set<ResourceLocation> registeredSet = new HashSet<>(registered);

        for (ResourceLocation id : registered) {
            SchoolGroup group = getGroupForSchool(id);
            if (group == null || !isGroupLearnable(group.id())) result.add(id);
        }

        for (SchoolGroup group : GROUPS.values()) {
            if (!registeredSet.contains(group.id()) && isGroupLearnable(group.id())) result.add(group.id());
        }

        return result;
    }

    public boolean isChoiceLearned(ResourceLocation id, Set<ResourceLocation> learned) {
        SchoolGroup group = GROUPS.get(id);
        return group == null ? learned.contains(id) : learned.containsAll(group.schools());
    }

    public Set<ResourceLocation> expandChoice(ResourceLocation id) {
        SchoolGroup group = GROUPS.get(id);
        return group == null ? Set.of(id) : group.schools();
    }

    public Set<ResourceLocation> expandChoices(Collection<ResourceLocation> ids) {
        Set<ResourceLocation> expanded = new LinkedHashSet<>();
        ids.forEach(id -> expanded.addAll(expandChoice(id)));

        return expanded;
    }

    public static void replaceGroupsFromServer(Collection<SchoolGroup> groups) {
        GROUPS.clear();

        for (SchoolGroup group : groups) {
            if (group != null && group.id() != null && group.nameKey() != null
                    && group.schools() != null && !group.schools().isEmpty()) {
                GROUPS.put(group.id(), new SchoolGroup(group.id(), group.nameKey(), Set.copyOf(group.schools())));
            }
        }
    }
}
