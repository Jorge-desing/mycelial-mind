package com.alex.mycelialmind.test;

import com.alex.mycelialmind.MycelialMind;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import net.minecraft.gametest.framework.GameTest;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;

/**
 * Central NeoForge GameTest registration and filter entrypoint ({@code -PgameTestFilter}).
 */
public final class MycelialGameTestRegistry {

    public static final String FILTER_PROPERTY = "mycelialmind.gameTestFilter";
    public static final String SHARD_PROPERTY = "mycelialmind.gameTestShard";

    private static final List<Class<?>> TEST_CLASSES = List.of(
            MycelialGameTests.class,
            EntityAiAndCombatGameTests.class,
            ColonyAndDialectsGameTests.class,
            WorldgenAndOutbreakGameTests.class,
            HomeostasisAndHyphalGameTests.class,
            PostMatriarchExpeditionGameTests.class,
            NeoForgeWave4GameTests.class);

    private MycelialGameTestRegistry() {}

    public static void onRegisterGameTests(RegisterGameTestsEvent event) {
        String rawFilter = System.getProperty(FILTER_PROPERTY, "").trim();
        int[] shard = parseShardSpec(System.getProperty(SHARD_PROPERTY, "").trim());
        int registered = 0;
        Set<String> availableBatches = new LinkedHashSet<>();
        List<String> availableClasses = new ArrayList<>(TEST_CLASSES.size());

        for (Class<?> testClass : TEST_CLASSES) {
            String className = testClass.getSimpleName();
            availableClasses.add(className);
            for (Method method : testClass.getDeclaredMethods()) {
                GameTest annotation = method.getAnnotation(GameTest.class);
                if (annotation == null) {
                    continue;
                }
                String batchName = annotation.batch().isBlank() ? "defaultBatch" : annotation.batch();
                availableBatches.add(batchName);
                if (matchesFilter(rawFilter, className, method.getName(), batchName)
                        && (shard == null || matchesShard(batchName, method.getName(), shard[0], shard[1]))) {
                    event.register(method);
                    registered++;
                }
            }
        }

        if (!rawFilter.isEmpty()) {
            if (registered == 0 && shard == null) {
                throw new IllegalArgumentException("No GameTest methods matched -PgameTestFilter='" + rawFilter
                        + "'. Available classes=" + availableClasses
                        + ", batches=" + availableBatches);
            }
            MycelialMind.LOGGER.info("Registered {} GameTests matching filter '{}'", registered, rawFilter);
        }
        if (shard != null) {
            MycelialMind.LOGGER.info("Registered {} GameTests for shard {}/{}", registered, shard[0], shard[1]);
        }
    }

    public static int[] parseShardSpec(String rawShard) {
        if (rawShard == null || rawShard.isBlank()) {
            return null;
        }
        String[] parts = rawShard.trim().split("/");
        if (parts.length != 2) {
            throw new IllegalArgumentException(
                    "Invalid -PgameTestShard='" + rawShard + "' (expected '<index>/<total>', e.g. '0/2')");
        }
        try {
            int index = Integer.parseInt(parts[0].trim());
            int total = Integer.parseInt(parts[1].trim());
            if (total < 1 || index < 0 || index >= total) {
                throw new IllegalArgumentException(
                        "Out-of-bounds -PgameTestShard='" + rawShard + "' (expected 0 <= index < total >= 1)");
            }
            return new int[] {index, total};
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException(
                    "Invalid -PgameTestShard='" + rawShard + "' (non-integer index or total)", ex);
        }
    }

    public static boolean matchesShard(String batchName, String methodName, int shardIndex, int shardTotal) {
        if (shardTotal <= 1) {
            return true;
        }
        String key = "defaultBatch".equals(batchName) ? methodName : batchName;
        return Math.floorMod(key.hashCode(), shardTotal) == shardIndex;
    }

    public static boolean matchesFilter(String rawFilter, String className, String methodName, String batchName) {
        if (rawFilter == null || rawFilter.isBlank()) {
            return true;
        }
        String qualifiedMethod = className + "." + methodName;
        String[] tokens = rawFilter.split(",");
        for (String rawToken : tokens) {
            String token = rawToken.trim();
            if (token.isEmpty()) {
                continue;
            }
            if (matchesToken(token, batchName)
                    || matchesToken(token, className)
                    || matchesToken(token, methodName)
                    || matchesToken(token, qualifiedMethod)) {
                return true;
            }
        }
        return false;
    }

    private static boolean matchesToken(String token, String candidate) {
        if (candidate == null || candidate.isEmpty()) {
            return false;
        }
        String lowerToken = token.toLowerCase(Locale.ROOT);
        String lowerCandidate = candidate.toLowerCase(Locale.ROOT);
        if (lowerToken.indexOf('*') >= 0) {
            StringBuilder regex = new StringBuilder(lowerToken.length() * 2 + 2);
            regex.append('^');
            for (int i = 0; i < lowerToken.length(); i++) {
                char c = lowerToken.charAt(i);
                if (c == '*') {
                    regex.append(".*");
                } else {
                    regex.append(Pattern.quote(String.valueOf(c)));
                }
            }
            regex.append('$');
            return Pattern.compile(regex.toString()).matcher(lowerCandidate).matches();
        }
        return lowerCandidate.equals(lowerToken) || lowerCandidate.startsWith(lowerToken);
    }
}
