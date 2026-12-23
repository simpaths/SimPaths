package microsim.gui.shell.parameter;

import java.lang.reflect.Field;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JDesktopPane;
import javax.swing.JInternalFrame;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import javax.swing.ScrollPaneConstants;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import simpaths.model.SimPathsModel;

/**
 * Project-local parameter frame with optional section panels.
 *
 * <p>JAS-mine creates one frame per simulation manager.  When a manager's
 * annotated fields use more than one section, this frame keeps that single
 * manager frame but groups the fields into side-by-side panels.</p>
 */
public class ParameterFrame extends JInternalFrame {

    private static final long serialVersionUID = 1L;

    private final Object target;
    private final List<MetawidgetBinder> binders = new ArrayList<>();
    private final List<DescriptiveSwingMetawidget> metawidgets = new ArrayList<>();
    private MetawidgetBinder macroParametersBinder;
    private DescriptiveSwingMetawidget macroParametersMetawidget;

    public ParameterFrame(Object target) {
        super();
        this.target = target;
        initialise();
    }

    @Override
    public void addNotify() {
        super.addNotify();
        if ("simpaths.experiment.SimPathsObserver".equals(target.getClass().getName())) {
            SwingUtilities.invokeLater(() -> positionBelowModelParameters(3));
        }
    }

    private void initialise() {
        setResizable(true);
        setTitle(frameTitle(target));

        Map<String, List<Field>> fieldsBySection = new LinkedHashMap<>();
        for (Field field : ParameterInspector.extractModelParameters(target.getClass())) {
            fieldsBySection.computeIfAbsent(ParameterInspector.getSection(field), ignored -> new ArrayList<>())
                    .add(field);
        }

        getContentPane().setLayout(new BorderLayout());

        JPanel sections = new JPanel();
        sections.setLayout(new BoxLayout(sections, BoxLayout.X_AXIS));
        boolean showSectionTitles = fieldsBySection.size() > 1;
        int sectionIndex = 0;
        for (Map.Entry<String, List<Field>> entry : fieldsBySection.entrySet()) {
            if (sectionIndex++ > 0) {
                sections.add(Box.createHorizontalStrut(8));
            }
            sections.add(createSectionPanel(entry.getKey(), showSectionTitles));
        }
        getContentPane().add(sections, BorderLayout.CENTER);

        pack();
        setVisible(true);
    }

    private JPanel createSectionPanel(String section, boolean showSectionTitle) {
        DescriptiveSwingMetawidget metawidget = createMetawidget(section);
        if ("Model Parameters".equals(section) && target instanceof SimPathsModel) {
            installStartYearRefresh(metawidget);
        }
        JScrollPane scrollPane = new JScrollPane(metawidget);
        scrollPane.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scrollPane.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED);
        Dimension contentSize = metawidget.getPreferredSize();
        Dimension scrollInsets = new Dimension(scrollPane.getInsets().left + scrollPane.getInsets().right,
                scrollPane.getInsets().top + scrollPane.getInsets().bottom);
        Dimension scrollSize = new Dimension(contentSize.width + scrollInsets.width,
                contentSize.height + scrollInsets.height);
        scrollPane.setPreferredSize(scrollSize);

        JPanel sectionPanel = new JPanel(new BorderLayout());
        if (showSectionTitle) {
            sectionPanel.setBorder(BorderFactory.createTitledBorder(section));
        }
        sectionPanel.setAlignmentY(Component.TOP_ALIGNMENT);
        sectionPanel.add(scrollPane, BorderLayout.CENTER);
        return sectionPanel;
    }

    private DescriptiveSwingMetawidget createMetawidget(String section) {
        DescriptiveSwingMetawidget metawidget = new DescriptiveSwingMetawidget();
        MetawidgetBinder binder = new MetawidgetBinder();
        metawidget.addWidgetProcessor(binder);
        metawidget.setInspector(new ParameterInspector(section));
        metawidget.setToInspect(target);
        binders.add(binder);
        metawidgets.add(metawidget);
        if ("Macro Parameters".equals(section)) {
            macroParametersBinder = binder;
            macroParametersMetawidget = metawidget;
        }
        return metawidget;
    }

    private void installStartYearRefresh(DescriptiveSwingMetawidget metawidget) {
        if (metawidget.getComponent("startYear") instanceof JSpinner startYearSpinner) {
            startYearSpinner.addChangeListener(event -> refreshStartYear(startYearSpinner.getValue()));
        } else if (metawidget.getComponent("startYear") instanceof JTextField startYearField) {
            startYearField.getDocument().addDocumentListener(new DocumentListener() {
                @Override
                public void insertUpdate(DocumentEvent event) {
                    refreshStartYear(startYearField.getText());
                }

                @Override
                public void removeUpdate(DocumentEvent event) {
                    refreshStartYear(startYearField.getText());
                }

                @Override
                public void changedUpdate(DocumentEvent event) {
                    refreshStartYear(startYearField.getText());
                }
            });
        }
    }

    private void refreshStartYear(Object value) {
        if (value instanceof Number number) {
            updateStartYear(number.intValue());
        } else if (value instanceof String text) {
            try {
                updateStartYear(Integer.parseInt(text.trim()));
            } catch (NumberFormatException ignored) {
                // Wait until the text field contains a complete year.
            }
        }
    }

    private void updateStartYear(int startYear) {
        ((SimPathsModel) target).setStartYear(startYear);
        refreshMacroParameters();
    }

    private void refreshMacroParameters() {
        if (macroParametersBinder != null && macroParametersMetawidget != null) {
            macroParametersBinder.rebind(target, macroParametersMetawidget);
        }
    }

    private void positionBelowModelParameters(int attemptsRemaining) {
        if (!(getParent() instanceof JDesktopPane desktop)) {
            return;
        }

        JInternalFrame modelParameters = null;
        for (JInternalFrame frame : desktop.getAllFrames()) {
            if ("Model Parameters".equals(frame.getTitle())) {
                modelParameters = frame;
                break;
            }
        }
        if (modelParameters == null) {
            if (attemptsRemaining > 0) {
                SwingUtilities.invokeLater(() -> positionBelowModelParameters(attemptsRemaining - 1));
            }
            return;
        }

        int x = modelParameters.getX();
        int y = modelParameters.getY() + modelParameters.getHeight() + 8;
        int width = Math.min(getWidth(), desktop.getWidth() - x);
        if (width > 0 && getHeight() > 0) {
            desktop.getDesktopManager().setBoundsForFrame(this, x, y, width, getHeight());
        }
    }

    private static String frameTitle(Object target) {
        return switch (target.getClass().getName()) {
            case "simpaths.model.SimPathsModel" -> "Model Parameters";
            case "simpaths.experiment.SimPathsObserver" -> "Chart Parameters";
            default -> target.getClass().getSimpleName();
        };
    }

    public void save() {
        for (int i = 0; i < metawidgets.size(); i++) {
            binders.get(i).save(metawidgets.get(i));
        }
    }
}
