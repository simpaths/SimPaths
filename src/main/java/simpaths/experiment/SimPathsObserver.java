package simpaths.experiment;

import java.awt.Color;
import java.awt.Dimension;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;

import javax.swing.JComponent;
import javax.swing.JDesktopPane;
import javax.swing.JInternalFrame;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.ScrollPaneConstants;
import javax.swing.SwingUtilities;

import net.miginfocom.swing.MigLayout;

import org.jfree.chart.ChartPanel;
import org.jfree.chart.axis.NumberAxis;
import org.jfree.chart.plot.XYPlot;

import microsim.FilteredCollection;
import microsim.annotation.GUIparameter;
import microsim.caching.OnceUntil;
import microsim.dev.statistics.CrossSection;
import microsim.dev.statistics.Stats;
import microsim.dev.statistics.WeightedCrossSection;
import microsim.dev.statistics.WeightedStats;
import microsim.engine.AbstractSimulationObserverManager;
import microsim.engine.SimulationCollectorManager;
import microsim.engine.SimulationManager;
import microsim.event.CommonEventType;
import microsim.event.EventGroup;
import microsim.event.EventListener;
import microsim.gui.GuiUtils;
import microsim.gui.shell.MicrosimShell;
import microsim.gui.plot.TimeSeriesSimulationPlotter;
import microsim.gui.plot.Weighted_PyramidPlotter;

import simpaths.data.Parameters;
import simpaths.data.filters.BenefitUnitFilters;
import simpaths.data.filters.Filters;
import simpaths.model.BenefitUnit;
import simpaths.model.Person;
import simpaths.model.SimPathsModel;
import simpaths.model.Validator;
import simpaths.model.enums.Country;
import simpaths.model.enums.Education;
import simpaths.model.enums.EducationLevel;
import simpaths.model.enums.Les_c4;


/**
 * Creates the small, fixed set of aggregate charts shown during a simulation.
 *
 * <p>Chart visibility is intentionally controlled at the global level only.
 * In particular, this class does not expose or construct regional, age,
 * gender, education, maternity, or convergence decompositions.</p>
 */
public class SimPathsObserver extends AbstractSimulationObserverManager implements EventListener {

    @GUIparameter(section = "Chart Parameters", name = "Show Charts", description = "Toggle all aggregate charts on/off")
    private Boolean showCharts = true;

    @GUIparameter(section = "Chart Parameters", name = "Show Validation Statistics", description = "Overlay available validation series")
    private Boolean showValidationStatistics = true;

    @GUIparameter(section = "Chart Parameters", name = "Chart Update Frequency", description = "Time-period between chart updates")
    private Double displayFrequency = 1.0;

    private Set<JInternalFrame> updateChartSet;
    private Set<JComponent> tabSet;

    private SimPathsModel model;
    private Validator validator;
    private int ordering = Parameters.OBSERVER_ORDERING;

    public SimPathsObserver(SimulationManager manager, SimulationCollectorManager simulationCollectionManager) {
        super(manager, simulationCollectionManager);
    }

    @Override
    public void buildObjects() {
        positionChartParametersBelowModel();
        if (!showCharts) {
            return;
        }

        model = (SimPathsModel) getManager();
        validator = new Validator();
        updateChartSet = new LinkedHashSet<>();
        tabSet = new LinkedHashSet<>();

        addAggregateCharts();

        JInternalFrame chartsFrame = new JInternalFrame("Charts");
        JTabbedPane tabbedPane = new JTabbedPane();
        chartsFrame.add(tabbedPane);
        for (JComponent plot : tabSet) {
            tabbedPane.addTab(plot.getName(), plot);
        }
        tabbedPane.setTabLayoutPolicy(JTabbedPane.SCROLL_TAB_LAYOUT);
        chartsFrame.setResizable(true);
        chartsFrame.setMaximizable(true);
        addChartsWindow(chartsFrame);
        SwingUtilities.invokeLater(this::positionChartParametersBelowModel);
    }

    private void positionChartParametersBelowModel() {
        if (MicrosimShell.currentShell == null) {
            return;
        }

        JDesktopPane desktop = MicrosimShell.currentShell.getJDesktopPane();
        JInternalFrame modelParameters = null;
        JInternalFrame chartParameters = null;
        for (JInternalFrame frame : desktop.getAllFrames()) {
            if ("Model Parameters".equals(frame.getTitle())) {
                modelParameters = frame;
            } else if ("Chart Parameters".equals(frame.getTitle())) {
                chartParameters = frame;
            }
        }

        if (modelParameters == null || chartParameters == null) {
            return;
        }

        int gap = 8;
        int x = modelParameters.getX();
        int y = modelParameters.getY() + modelParameters.getHeight() + gap;
        int width = Math.min(chartParameters.getWidth(), desktop.getWidth() - x);
        int height = chartParameters.getHeight();
        if (width > 0 && height > 0) {
            desktop.getDesktopManager().setBoundsForFrame(chartParameters, x, y, width, height);
        }
    }

    private void addChartsWindow(JInternalFrame chartsFrame) {
        JDesktopPane desktop = MicrosimShell.currentShell.getJDesktopPane();
        Dimension desktopSize = desktop.getSize();
        int gap = 8;
        int rightEdge = 0;
        int bottomEdge = 0;

        for (JInternalFrame frame : desktop.getAllFrames()) {
            if (frame.isClosed() || !frame.isVisible()) {
                continue;
            }
            rightEdge = Math.max(rightEdge, frame.getX() + frame.getWidth());
            bottomEdge = Math.max(bottomEdge, frame.getY() + frame.getHeight());
        }

        int x = rightEdge + gap;
        int y = 0;
        int width = desktopSize.width - x;
        int height = Math.min(660, desktopSize.height);

        // If the right-hand area is too narrow, use the empty space below the
        // existing frames instead.  This keeps the charts fully visible on
        // smaller desktops without covering the parameter frame.
        if (width < 320) {
            x = 0;
            y = bottomEdge + gap;
            width = desktopSize.width;
            height = desktopSize.height - y;
        }

        if (width > 0 && height > 0) {
            GuiUtils.addWindow(chartsFrame, x, y, width, height);
        } else {
            // Retain a usable fallback for the brief interval before the
            // desktop has been laid out by Swing.
            GuiUtils.addWindow(chartsFrame, 300, 0, 1560, 660);
        }
    }

    private void addAggregateCharts() {
        List<Color> colors = chartColors();
        addPopulationPyramid();
        addIndividualsByAge(colors);
        addActivityStatus(colors);
        addHomeownershipStatus(colors);
        addEducation(colors);
        addCohabitation(colors);
        addDisability(colors);
        addHealthScores();
        addEmployment();
        addIncomeCharts();
        addPoverty(colors);
        addDisposableIncome();
    }

    private void addPopulationPyramid() {
        var engine = getEngine();
        var males = new FilteredCollection<>(model::getPersons, Filters.male());
        var females = new FilteredCollection<>(model::getPersons, Filters.female());
        var malesCs = new WeightedCrossSection<>(males, Person::getDemAge, Person::getWeight)
                .oncePerSimTime(engine);
        var femalesCs = new WeightedCrossSection<>(females, Person::getDemAge, Person::getWeight)
                .oncePerSimTime(engine);

        Weighted_PyramidPlotter plot = new Weighted_PyramidPlotter();
        plot.setScalingFactor(model.getScalingFactor());
        plot.setLeft(malesCs);
        plot.setRight(femalesCs);

        updateChartSet.add(plot);
        tabSet.add(createScrollPaneFromPlots(Set.of(plot), "Population Pyramid", 1));
    }

    private void addIndividualsByAge(List<Color> colors) {
        var engine = getEngine();
        List<AgeRange> ranges = List.of(
                new AgeRange(0, 18),
                new AgeRange(0, 0),
                new AgeRange(2, 10),
                new AgeRange(11, 15),
                new AgeRange(19, 25),
                new AgeRange(40, 59),
                new AgeRange(60, 79),
                new AgeRange(80, 100));

        var shares = ranges.stream()
                .map(range -> new FilteredCollection<>(model::getPersons, range))
                .map(collection -> new CrossSection<>(collection, Person::getWeight))
                .map(Stats::supplier)
                .map(stats -> OnceUntil.timeChanges(() -> stats.get().sum(), engine))
                .toList();

        TimeSeriesSimulationPlotter plot = new TimeSeriesSimulationPlotter("Individuals by age", "");
        for (int i = 0; i < ranges.size(); i++) {
            AgeRange range = ranges.get(i);
            String label = range.from() + "-" + range.to() + " yo";
            plot.addSource(label, shares.get(i), colors.get(i), false);
            if (showValidationStatistics) {
                plot.addSource(label + " projection",
                        () -> validator.getPopulationProjectionByAge(range.from(), range.to()),
                        colors.get(i), true);
            }
        }
        addPlot(plot, "Individuals by age");
    }

    private void addActivityStatus(List<Color> colors) {
        var engine = getEngine();
        List<Function<Person, Number>> statuses = List.of(
                Person::getEmployed,
                Person::getNonwork,
                Person::getStudent,
                Person::getRetired,
                person -> {
                    Les_c4 status = person.getLabC4();
                    return (status == Les_c4.NotEmployed || status == Les_c4.Retired) ? 1 : 0;
                });
        List<String> labels = List.of("Employed", "Not Employed", "Student", "Retired", "Not Employed / Retired");

        TimeSeriesSimulationPlotter plot = new TimeSeriesSimulationPlotter("Share of individuals by activity status", "");
        for (int i = 0; i < statuses.size(); i++) {
            var crossSection = new WeightedCrossSection<>(model::getPersons, statuses.get(i), Person::getWeight);
            var stats = WeightedStats.supplier(crossSection);
            plot.addSource(labels.get(i), () -> stats.get().mean(), colors.get(i), false);
        }
        if (showValidationStatistics) {
            plot.addSource("Employed validation",
                    () -> Parameters.validationActivityStatus(model.getYear(), "employed"), colors.get(0), true);
            plot.addSource("Not Employed / Retired validation",
                    () -> Parameters.validationActivityStatus(model.getYear(), "notemployedretired"), colors.get(4), true);
            plot.addSource("Student validation",
                    () -> Parameters.validationActivityStatus(model.getYear(), "student"), colors.get(2), true);
        }
        addPlot(plot, "Activity status");
    }

    private void addHomeownershipStatus(List<Color> colors) {
        var crossSection = new WeightedCrossSection<>(model::getBenefitUnits,
                benefitUnit -> benefitUnit.isHousingOwned() ? 1 : 0,
                BenefitUnit::getWeight);
        var stats = WeightedStats.supplier(crossSection);
        TimeSeriesSimulationPlotter plot = new TimeSeriesSimulationPlotter("Share of benefit units owning homes", "");
        plot.addSource("Homeowners", () -> stats.get().mean(), colors.get(0), false);
        if (showValidationStatistics) {
            plot.addSource("Homeowners validation",
                    () -> Parameters.validationHomeOwnership(model.getYear()), colors.get(0), true);
        }
        addPlot(plot, "Homeownership status");
    }

    private void addEducation(List<Color> colors) {
        var filter = Filters.ageRange(18, 100).and(Filters.employment(Les_c4.Student).negate());
        var filtered = new FilteredCollection<>(model::getPersons, filter).oncePerSimTime(getEngine());
        var low = WeightedStats.supplier(new WeightedCrossSection<>(filtered, Person::getLowEducation, Person::getWeight));
        var medium = WeightedStats.supplier(new WeightedCrossSection<>(filtered, Person::getMidEducation, Person::getWeight));
        var high = WeightedStats.supplier(new WeightedCrossSection<>(filtered, Person::getHighEducation, Person::getWeight));

        TimeSeriesSimulationPlotter plot = new TimeSeriesSimulationPlotter(
                "Education level of over-17 yo's (excluding students)", "");
        plot.addSource("Low", () -> low.get().mean(), colors.get(0), false);
        plot.addSource("Medium", () -> medium.get().mean(), colors.get(1), false);
        plot.addSource("High", () -> high.get().mean(), colors.get(2), false);
        if (showValidationStatistics) {
            plot.addSource("Validation Low",
                    () -> Parameters.validationEduc(model.getYear(), EducationLevel.Low), colors.get(0), true);
            plot.addSource("Validation Medium",
                    () -> Parameters.validationEduc(model.getYear(), EducationLevel.Medium), colors.get(1), true);
            plot.addSource("Validation High",
                    () -> Parameters.validationEduc(model.getYear(), EducationLevel.High), colors.get(2), true);
        }
        addPlot(plot, "Education");
    }

    private void addCohabitation(List<Color> colors) {
        var crossSection = new WeightedCrossSection<>(model::getBenefitUnits,
                BenefitUnit::getCoupleDummy, BenefitUnit::getWeight);
        var stats = WeightedStats.supplier(crossSection);
        TimeSeriesSimulationPlotter plot = new TimeSeriesSimulationPlotter("Share of couples", "");
        plot.addSource("National", () -> stats.get().mean(), colors.get(0), false);
        if (showValidationStatistics) {
            plot.addSource("Validation national",
                    () -> Parameters.validationPartnered(model.getYear()), colors.get(0), true);
        }
        addPlot(plot, "Cohabitation");
    }

    private void addDisability(List<Color> colors) {
        var adults = new FilteredCollection<>(model::getPersons, Filters.ageRange(16, 100));
        var crossSection = new WeightedCrossSection<>(adults, Person::getBadHealth, Person::getWeight);
        var stats = WeightedStats.supplier(crossSection);
        TimeSeriesSimulationPlotter plot = new TimeSeriesSimulationPlotter("Disability rate", "");
        plot.addSource("National", () -> stats.get().mean(), colors.get(0), false);
        addPlot(plot, "Disability");
    }

    private void addHealthScores() {
        addPersonMeanPlot("Mental health MCS score", "", Person::getHealthMentalMcs, Filters.ageRange(16, 100));
        addPersonMeanPlot("Physical health PCS score", "", Person::getHealthPhysicalPcs, Filters.ageRange(16, 100));
        addPersonMeanPlot("Life satisfaction score", "", Person::getDemLifeSatScore0to10, Filters.ageRange(16, 100));
    }

    private void addEmployment() {
        addPersonMeanPlot("Employment rate (18 - 64)", "", Person::getEmployed, Filters.ageRange(18, 64), "Employment");
    }

    private void addIncomeCharts() {
        String currency = model.getCountry().equals(Country.UK) ? "£" : "€";
        var employed = Filters.employment(Les_c4.EmployedOrSelfEmployed)
                .and(Filters.grossEarningsYearlyAtLeast(0.0))
                .and(person -> person.getLabourSupplyHoursWeekly() > 0);
        addPersonMeanPlot("Yearly gross earnings", currency, Person::getGrossEarningsYearly, employed, "Gross Earnings");
        addPersonMeanPlot("Hourly wages", currency, Person::getHourlyWageRate1, employed, "Hourly wages");
        addPersonMeanPlot("Hours of work weekly", "Hours", Person::getDoubleLabourSupplyHoursWeekly, employed, "Hours of work");
    }

    private void addPoverty(List<Color> colors) {
        var validIncome = new FilteredCollection<>(model::getBenefitUnits, BenefitUnitFilters.validIncome());
        var householdCrossSection = new WeightedCrossSection<>(validIncome,
                BenefitUnit::getYPvrtyFlag, BenefitUnit::getWeight);
        var householdStats = WeightedStats.supplier(householdCrossSection);

        var children = new FilteredCollection<>(model::getPersons,
                Filters.child().and(Filters.validIncome()));
        var childCrossSection = new WeightedCrossSection<>(children,
                Person::getAtRiskOfPoverty, Person::getWeight);
        var childStats = WeightedStats.supplier(childCrossSection);

        TimeSeriesSimulationPlotter plot = new TimeSeriesSimulationPlotter("Poverty risk", "");
        plot.addSource("Households", () -> householdStats.get().mean(), colors.get(0), false);
        plot.addSource("Children", () -> childStats.get().mean(), colors.get(1), false);
        addPlot(plot, "Poverty");
    }

    private void addDisposableIncome() {
        var validIncome = new FilteredCollection<>(model::getBenefitUnits, BenefitUnitFilters.validIncome());
        var crossSection = new WeightedCrossSection<>(validIncome,
                BenefitUnit::getEquivalisedDisposableIncomeYearly, BenefitUnit::getWeight);
        var stats = WeightedStats.supplier(crossSection);
        String currency = model.getCountry().equals(Country.UK) ? "£" : "€";
        TimeSeriesSimulationPlotter plot = new TimeSeriesSimulationPlotter("Equivalised disposable income", currency);
        plot.addSource("National", () -> stats.get().mean(), Color.BLACK, false);
        addPlot(plot, "Disposable income");
    }

    private void addPersonMeanPlot(String title,
            String yAxis,
            Function<? super Person, ? extends Number> observable,
            Predicate<Person> filter) {
        addPersonMeanPlot(title, yAxis, observable, filter, title);
    }

    private void addPersonMeanPlot(String title,
            String yAxis,
            Function<? super Person, ? extends Number> observable,
            Predicate<Person> filter,
            String tabName) {
        var filtered = new FilteredCollection<>(model::getPersons, filter).oncePerSimTime(getEngine());
        var crossSection = new WeightedCrossSection<>(filtered, observable, Person::getWeight);
        var stats = WeightedStats.supplier(crossSection);
        TimeSeriesSimulationPlotter plot = new TimeSeriesSimulationPlotter(title, yAxis);
        plot.addSource("National", () -> stats.get().mean(), Color.BLACK, false);
        addPlot(plot, tabName);
    }

    private void addPlot(TimeSeriesSimulationPlotter plot, String name) {
        configureYearAxis(plot);
        plot.setName(name);
        updateChartSet.add(plot);
        tabSet.add(plot);
    }

    /**
     * The simulation advances in whole years, so the time axis should not
     * suggest sub-annual observations.  TimeSeriesSimulationPlotter keeps its
     * JFreeChart inside the ChartPanel content pane; configure the shared axis
     * here so every time-series chart gets the same year-only formatting.
     */
    private static void configureYearAxis(TimeSeriesSimulationPlotter plot) {
        if (!(plot.getContentPane() instanceof ChartPanel chartPanel)) {
            return;
        }

        XYPlot xyPlot = chartPanel.getChart().getXYPlot();
        if (xyPlot.getDomainAxis() instanceof NumberAxis yearAxis) {
            yearAxis.setStandardTickUnits(NumberAxis.createIntegerTickUnits());
            yearAxis.setNumberFormatOverride(new DecimalFormat("0"));
        }
    }

    private static List<Color> chartColors() {
        List<Color> colors = new ArrayList<>();
        colors.add(new Color(162, 56, 255));
        colors.add(new Color(254, 131, 0));
        colors.add(new Color(151, 144, 0));
        colors.add(new Color(0, 144, 15));
        colors.add(new Color(0, 53, 144));
        colors.add(new Color(254, 0, 0));
        colors.add(new Color(198, 0, 190));
        colors.add(new Color(175, 0, 0));
        return colors;
    }

    @Override
    public void buildSchedule() {
        if (!showCharts || updateChartSet == null) {
            return;
        }

        EventGroup chartingEvents = new EventGroup();
        for (JInternalFrame plot : updateChartSet) {
            chartingEvents.addEvent(plot, CommonEventType.Update);
        }
        getEngine().getEventQueue().scheduleRepeat(chartingEvents,
                model.getStartYear(), ordering, displayFrequency);
    }

    private JScrollPane createScrollPaneFromPlots(Set<JInternalFrame> internalFrames,
            String name,
            int columns) {
        MigLayout layout = new MigLayout("wrap " + columns, "fill, grow", "fill, grow");
        JPanel panel = new JPanel(layout);
        for (JInternalFrame internalFrame : internalFrames) {
            internalFrame.setVisible(true);
            internalFrame.setResizable(false);
            panel.add(internalFrame);
        }
        JScrollPane frame = new JScrollPane(panel,
                ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
                ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        frame.setName(name);
        return frame;
    }

    @Override
    public void onEvent(Enum<?> type) {
        // The aggregate chart frames update through the scheduled charting event group.
    }

    public Double getDisplayFrequency() {
        return displayFrequency;
    }

    public void setDisplayFrequency(Double displayFrequency) {
        this.displayFrequency = displayFrequency;
    }

    public Boolean getShowCharts() {
        return showCharts;
    }

    public void setShowCharts(Boolean showCharts) {
        this.showCharts = showCharts;
    }

    public Boolean getShowValidationStatistics() {
        return showValidationStatistics;
    }

    public void setShowValidationStatistics(Boolean showValidationStatistics) {
        this.showValidationStatistics = showValidationStatistics;
    }
}

record AgeRange(int from, int to) implements Predicate<Person> {
    @Override
    public boolean test(Person person) {
        return Filters.ageRange(from, to).test(person);
    }
}
