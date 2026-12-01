package org.holy.unraveling_spells.config;

import com.google.gson.*;
import io.redspace.ironsspellbooks.api.registry.SchoolRegistry;
import io.redspace.ironsspellbooks.api.registry.SpellRegistry;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import net.minecraft.ResourceLocationException;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.chat.Component;
import net.minecraftforge.fml.loading.FMLPaths;
import org.holy.unraveling_spells.Unraveling_spells;

import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.util.*;

public class SchoolGroupManager {
    public record SchoolGroup(ResourceLocation id, String nameKey, Set<ResourceLocation> schools) {}

    private static final Map<ResourceLocation, SchoolGroup> GROUPS = new LinkedHashMap<>();
    private static final File configFile;
    private static final File exampleFile;

    static {
        configFile = FMLPaths.CONFIGDIR.get().resolve("unraveling_spells").resolve("school_groups.json").toFile();
        exampleFile = new File(configFile.getParentFile(), "school_groups_example.txt");
        loadConfig();
    }

    public static void loadConfig() {
        ensureConfigDirectory();

        if (!configFile.exists()) {
            createDefaultConfig();
            return;
        }

        try (FileReader reader = new FileReader(configFile)) {
            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
            JsonObject groups = root.has("groups")
                    ? root.getAsJsonObject("groups")
                    : new JsonObject();

            GROUPS.clear();
            Set<ResourceLocation> assignedSchools = new HashSet<>();

            for (Map.Entry<String, JsonElement> entry : groups.entrySet()) {
                ResourceLocation groupId = parseGroupId(entry.getKey());
                if (groupId == null || !entry.getValue().isJsonObject()) {
                    continue;
                }

                JsonObject groupJson = entry.getValue().getAsJsonObject();
                String nameKey = groupJson.has("name")
                        ? groupJson.get("name").getAsString()
                        : "school." + groupId.getNamespace() + "." + groupId.getPath();

                Set<ResourceLocation> schools = new LinkedHashSet<>();
                JsonArray schoolArray = groupJson.has("schools")
                        ? groupJson.getAsJsonArray("schools")
                        : new JsonArray();

                for (JsonElement element : schoolArray) {
                    if (!element.isJsonPrimitive()
                            || !element.getAsJsonPrimitive().isString()) {
                        continue;
                    }

                    ResourceLocation schoolId = parseSchoolId(element.getAsString());
                    if (schoolId != null) {
                        schools.add(schoolId);
                    }
                }

                if (schools.isEmpty() || schools.contains(groupId)) {
                    Unraveling_spells.LOGGER.warn("Skipping empty or self-referencing school group: {}", groupId);
                    continue;
                }
                if (schools.stream().anyMatch(assignedSchools::contains)) {
                    Unraveling_spells.LOGGER.warn(
                            "Skipping school group {} because a member school is already assigned to another group",
                            groupId);
                    continue;
                }
                assignedSchools.addAll(schools);
                GROUPS.put(groupId, new SchoolGroup(groupId, nameKey, schools));
            }
        } catch (IOException | JsonParseException | IllegalStateException e) {
            Unraveling_spells.LOGGER.error(
                    "Failed to load school groups configuration: {}", e.getMessage()
            );
        }
    }

    private static void ensureConfigDirectory() {
        File parent = configFile.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            Unraveling_spells.LOGGER.error("Failed to create school groups config directory: {}", parent.getAbsolutePath());
        }
    }

    private static void createDefaultConfig() {
        ensureConfigDirectory();

        JsonObject json = new JsonObject();
        JsonObject groups = new JsonObject();

        json.add("groups", groups);

        Gson gson = new GsonBuilder().setPrettyPrinting().create();

        try (FileWriter writer = new FileWriter(configFile)) {
            gson.toJson(json, writer);
            Unraveling_spells.LOGGER.info("Default school groups configuration created: {}", configFile.getAbsolutePath());
        } catch (IOException e) {
            Unraveling_spells.LOGGER.error("Failed to create default school groups configuration: {}", e.getMessage());
        }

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

        try (FileWriter exampleWriter = new FileWriter(exampleFile)) {
            exampleWriter.write(exampleText);
            Unraveling_spells.LOGGER.info("Example school groups configuration created: {}", exampleFile.getAbsolutePath());
        } catch (IOException e) {
            Unraveling_spells.LOGGER.error("Failed to create example school groups configuration: {}", e.getMessage());
        }
    }

    private static ResourceLocation parseSchoolId(String schoolId) {
        try {
            return ResourceLocation.parse(schoolId);
        } catch (ResourceLocationException e) {
            Unraveling_spells.LOGGER.warn("Skipping invalid school id in school groups configuration: {}", schoolId);
            return null;
        }
    }

    private static ResourceLocation parseGroupId(String groupId) {
        try {
            return groupId.contains(":")
                    ? ResourceLocation.parse(groupId)
                    : ResourceLocation.fromNamespaceAndPath(Unraveling_spells.MODID, groupId);
        } catch (ResourceLocationException e) {
            Unraveling_spells.LOGGER.warn("Skipping invalid school group id in configuration: {}", groupId);
            return null;
        }
    }

    public int getGroupsCount() {
        return GROUPS.size();
    }

    public List<SchoolGroup> getGroups() {
        return List.copyOf(GROUPS.values());
    }

    public static void replaceGroupsFromServer(Collection<SchoolGroup> groups) {
        GROUPS.clear();
        for (SchoolGroup group : groups) {
            if (group != null && group.id() != null && group.nameKey() != null
                    && group.schools() != null && !group.schools().isEmpty()) {
                GROUPS.put(group.id(), new SchoolGroup(
                        group.id(), group.nameKey(), new LinkedHashSet<>(group.schools())));
            }
        }
    }

    public List<ResourceLocation> getGroupIds() {
        return List.copyOf(GROUPS.keySet());
    }

    public boolean containsGroup(ResourceLocation id) {
        return GROUPS.containsKey(id);
    }

    public SchoolGroup getGroup(ResourceLocation id) {
        return GROUPS.get(id);
    }

    public String getName(ResourceLocation groupId) {
        SchoolGroup group = GROUPS.get(groupId);
        return group == null ? groupId.toString() : group.nameKey();
    }

    public static Component getNameComponent(String name) {
        return name.startsWith("school.") ? Component.translatable(name) : Component.literal(name);
    }

    public Set<ResourceLocation> getSchools(ResourceLocation groupId) {
        SchoolGroup group = GROUPS.get(groupId);
        return group == null ? Set.of() : group.schools();
    }

    public List<AbstractSpell> getSpells(ResourceLocation groupId) {
        Set<ResourceLocation> members = getSchools(groupId);
        if (members.isEmpty()) return List.of();

        return SpellRegistry.getEnabledSpells().stream()
                .filter(spell -> spell.getSchoolType() != null)
                .filter(spell -> members.contains(spell.getSchoolType().getId()))
                .toList();
    }

    public SchoolGroup getGroupForSchool(ResourceLocation schoolId) {
        for (SchoolGroup group : GROUPS.values()) {
            if (group.schools().contains(schoolId)) return group;
        }
        return null;
    }

    public boolean isGroupedSchool(ResourceLocation schoolId) {
        return getGroupForSchool(schoolId) != null;
    }

    public boolean isGroupLearnable(ResourceLocation groupId) {
        SchoolGroup group = GROUPS.get(groupId);
        if (group == null || group.schools().isEmpty()) return false;

        try {
            return group.schools().stream().allMatch(id ->
                    SchoolRegistry.getSchool(id) != null
                            && !Configuration.isSchoolLearningDisabled(id)
                            && (Configuration.isEldritchSchoolLearningEnabled()
                            || !SchoolRegistry.ELDRITCH.get().getId().equals(id)));
        } catch (IllegalStateException configNotLoaded) {
            return false;
        }
    }

    public List<ResourceLocation> getVisibleSchoolIds(Collection<ResourceLocation> registeredSchoolIds) {
        List<ResourceLocation> result = new ArrayList<>();
        Set<ResourceLocation> registered = new HashSet<>(registeredSchoolIds);
        for (ResourceLocation id : registeredSchoolIds) {
            SchoolGroup group = getGroupForSchool(id);
            if (group == null || !isGroupLearnable(group.id())) result.add(id);
        }
        for (SchoolGroup group : GROUPS.values()) {
            if (!registered.contains(group.id()) && isGroupLearnable(group.id())) result.add(group.id());
        }
        return result;
    }

    public boolean isChoiceLearned(ResourceLocation choiceId, Set<ResourceLocation> learnedSchools) {
        SchoolGroup group = GROUPS.get(choiceId);
        return group == null ? learnedSchools.contains(choiceId) : learnedSchools.containsAll(group.schools());
    }

    public Set<ResourceLocation> expandChoice(ResourceLocation choiceId) {
        SchoolGroup group = GROUPS.get(choiceId);
        return group == null ? Set.of(choiceId) : group.schools();
    }

    public Set<ResourceLocation> expandChoices(Collection<ResourceLocation> choiceIds) {
        Set<ResourceLocation> result = new LinkedHashSet<>();
        for (ResourceLocation id : choiceIds) result.addAll(expandChoice(id));
        return result;
    }
}
