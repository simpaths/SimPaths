package simpaths.model.macro;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import simpaths.model.Person;
import simpaths.model.enums.Labour;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class UKMacroBundleTest {
    private static final Path ROOT = Path.of("input", "MacroModel");
    private static final Path DSGE = ROOT.resolve("dsge");

    @ParameterizedTest
    @MethodSource("handoffYears")
    void loadsTheMatchingHandoffAndAppliesFeedback(int startYear) {
        Path bundle = bundleForYear(startYear);
        MacroModelManager manager = ramseyManager(bundle);
        MacroModelManager mismatch = ramseyManager(bundle);

        Person worker = mock(Person.class);
        double[] weight = {1.0};
        when(worker.getWeight()).thenAnswer(invocation -> weight[0]);
        when(worker.getDemAge()).thenReturn(40);
        when(worker.atRiskOfWork()).thenReturn(true);
        when(worker.getLabourSupplyWeekly()).thenReturn(Labour.ZERO);
        when(worker.getLabourSupplyHoursWeekly()).thenReturn(40);
        when(worker.getLabWageFullTimeHrly()).thenReturn(15.0);

        Set<Person> people = Set.of(worker);
        RuntimeException wrongHandoff = assertThrows(RuntimeException.class,
                () -> mismatch.updateEquilibrium(startYear + 1, startYear + 1, "UK", people));
        assertTrue(wrongHandoff.toString().contains("handoff") ||
                (wrongHandoff.getCause() != null && wrongHandoff.getCause().toString().contains("handoff")));

        manager.updateEquilibrium(startYear, startYear, "UK", people);
        manager.applyRamseyRecursiveFeedback(startYear, people);
        assertTrue(manager.getRamseyTrend().isSolved());
        double initialWage = manager.getWageDeviation();
        for (int year = startYear + 1; year <= startYear + 3; year++) {
            weight[0] = year == startYear + 1 ? 1.0 : 1.1;
            manager.updateEquilibrium(year, startYear, "UK", people);
            manager.latchStartYearAnchorsPostLabourMarket(year, people);
            manager.applyRamseyRecursiveFeedback(year, people);
        }
        assertTrue(manager.isStartYearLatched());
        assertTrue(manager.getWageDeviation() > initialWage);
    }

    @ParameterizedTest
    @MethodSource("impulseResponseCases")
    void replaysAOneSigmaDynareImpulse(int startYear, String shock) throws IOException {
        Path bundle = bundleForYear(startYear);
        DSGEModel model = new DSGEModel();
        model.setLogEnabled(false);
        model.loadFromDirectory(bundle.toString());
        assertTrue(model.isLoaded());

        int shockIndex = List.of(model.getShockNames()).indexOf(shock);
        assertTrue(shockIndex >= 0);
        List<String> rows = Files.readAllLines(DSGE.resolve("irfs_" + shock + ".csv"));
        assertTrue(rows.size() > 1);
        List<String> columns = List.of(rows.getFirst().split(","));
        int wage = columns.indexOf("w");
        int hours = columns.indexOf("h");
        assertTrue(wage >= 0 && hours >= 0);

        for (int row = 1; row < rows.size(); row++) {
            double[] innovations = new double[model.getNumShocks()];
            if (row == 1) {
                innovations[shockIndex] = 1.0;
            }
            DSGEState state = model.stepQuarterly(innovations);
            String[] expected = rows.get(row).split(",");
            double wagePerWorker = Double.parseDouble(expected[wage]);
            double hoursPerWorker = Double.parseDouble(expected[hours]);
            assertEquals(wagePerWorker - hoursPerWorker, state.getHourlyWageDeviation(), 1e-8,
                    "Hourly wage response at horizon " + row);
        }
    }

    @ParameterizedTest
    @MethodSource("handoffYears")
    void bundleFilesMatchTheirProvenance(int startYear) throws Exception {
        Path bundle = bundleForYear(startYear);
        verifyOutputs(bundle, outputHashes(bundle, bundle));
    }

    private static List<FileHash> outputHashes(Path bundle, Path directory) throws IOException {
        return readProvenance(bundle).stream()
                .filter(entry -> entry.file().startsWith(directory))
                .toList();
    }

    private static void verifyOutputs(Path bundle, List<FileHash> outputs) throws Exception {
        assertFalse(Files.exists(bundle.resolve("BUNDLE_NOT_VERIFIED.txt")), "Unverified bundle: " + bundle);
        assertFalse(outputs.isEmpty(), "No exported file hashes in " + bundle);
        for (FileHash output : outputs) {
            assertTrue(Files.isRegularFile(output.file()), "Bundle file is missing: " + output.file());
            assertEquals(output.expected(), sha256(output), output.file().toString());
        }
    }

    @Test
    @EnabledIfSystemProperty(named = "simpaths.macro.checkSources", matches = "true")
    void bundleSourcesMatchTheUkCheckout() throws Exception {
        // Shared inputs such as the population workbook need only one check per recorded hash.
        Map<FileHash, List<Integer>> sourceYears = new LinkedHashMap<>();
        for (int startYear : handoffYears().toList()) {
            Path bundle = bundleForYear(startYear);
            List<FileHash> inputs = readProvenance(bundle).stream()
                    .filter(entry -> !entry.file().startsWith(ROOT))
                    .toList();
            assertFalse(inputs.isEmpty(), "No source hashes in " + bundle);
            for (FileHash input : inputs) {
                sourceYears.computeIfAbsent(input, key -> new ArrayList<>()).add(startYear);
            }
        }

        List<String> stale = new ArrayList<>();
        for (var entry : sourceYears.entrySet()) {
            FileHash input = entry.getKey();
            if (!Files.isRegularFile(input.file()) || !input.expected().equals(sha256(input))) {
                stale.add(input.file() + " (start years " + entry.getValue() + ")");
            }
        }
        assertTrue(stale.isEmpty(), () -> "Changed or missing UK macro inputs:\n" + String.join("\n", stale));
    }

    private record FileHash(Path file, String mode, String expected) {}

    private static List<FileHash> readProvenance(Path bundle) throws IOException {
        List<FileHash> hashes = new ArrayList<>();
        for (String line : Files.readAllLines(bundle.resolve("BUNDLE_PROVENANCE.txt"))) {
            if (!line.startsWith("sha256 ")) {
                continue;
            }
            String[] fields = line.split(" ", 4);
            assertEquals(4, fields.length, "Malformed hash in " + bundle);
            assertTrue("t".equals(fields[1]) || "b".equals(fields[1]), "Unexpected hash mode: " + fields[1]);
            Path file = Path.of(fields[3]).normalize();
            if (file.startsWith(ROOT)) {
                assertTrue(file.startsWith(bundle) || file.startsWith(DSGE),
                        "Unexpected bundle path in " + bundle + ": " + file);
            }
            hashes.add(new FileHash(file, fields[1], fields[2]));
        }
        return hashes;
    }

    private static String sha256(FileHash entry) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        byte[] bytes = Files.readAllBytes(entry.file());
        if ("t".equals(entry.mode())) {
            for (byte value : bytes) {
                if (value != '\r') {
                    digest.update(value);
                }
            }
        } else {
            digest.update(bytes);
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    @Test
    void sharedDsgeFilesMatchTheirProvenance() throws Exception {
        List<FileHash> shared = outputHashes(bundleForYear(2023), DSGE);
        verifyOutputs(DSGE, shared);
        try (Stream<Path> files = Files.list(DSGE)) {
            assertEquals(files.filter(Files::isRegularFile).sorted().toList(),
                    shared.stream().map(FileHash::file).sorted().toList());
        }
    }

    @ParameterizedTest
    @MethodSource("handoffYears")
    void usesTheSameDsgeFitForEachHandoff(int startYear) throws IOException {
        Path bundle = bundleForYear(startYear);
        assertEquals(DSGE, DSGEModel.dsgeDirectory(bundle));
        List<FileHash> shared = outputHashes(bundle, DSGE);
        assertEquals(outputHashes(bundleForYear(2023), DSGE), shared);
        for (FileHash entry : shared) {
            assertFalse(Files.exists(bundle.resolve(entry.file().getFileName())), entry.file().toString());
        }
    }

    @Test
    void prefersSelfContainedDsgeExport(@TempDir Path root) throws IOException {
        Path bundle = Files.createDirectory(root.resolve("custom"));
        Files.createDirectory(root.resolve("dsge"));
        Files.copy(DSGE.resolve("model_info.json"), bundle.resolve("model_info.json"));
        assertEquals(bundle, DSGEModel.dsgeDirectory(bundle));
    }

    @Test
    void defaultUkBundleIsThe2023Handoff() {
        MacroModelManager manager = new MacroModelManager();
        Path resolved = Path.of(manager.resolveBundleDir("UK")).toAbsolutePath().normalize();
        assertEquals(bundleForYear(2023).toAbsolutePath().normalize(), resolved);
    }

    private static Stream<Integer> handoffYears() {
        return IntStream.rangeClosed(2011, 2023).boxed();
    }

    private static Stream<Arguments> impulseResponseCases() {
        return Stream.concat(handoffYears().map(year -> Arguments.of(year, "eps_r")),
                Stream.of(Arguments.of(2019, "eps_h")));
    }

    private static Path bundleForYear(int startYear) {
        return ROOT.resolve(startYear + "q1");
    }

    private static MacroModelManager ramseyManager(Path bundle) {
        MacroModelManager manager = new MacroModelManager();
        manager.setMacroBundleDir(bundle.toString());
        manager.setEnabled(true);
        manager.setUseDsge(false);
        manager.setUseRamseyTrend(true);
        return manager;
    }
}
