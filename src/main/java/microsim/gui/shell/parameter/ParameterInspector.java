package microsim.gui.shell.parameter;

import microsim.annotation.GUIparameter;
import microsim.annotation.ModelParameter;
import org.metawidget.inspector.iface.Inspector;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

/**
 * Parameter inspector used by the JAS-mine parameter frame.
 *
 * <p>The dependency version exposes the Java field name as the Metawidget
 * property label.  Keep the field name as the property name (so binding and
 * existing configuration keys continue to work), but use the annotation's
 * display name when one is supplied.</p>
 */
public class ParameterInspector implements Inspector {

    private final String section;

    public ParameterInspector() {
        this(null);
    }

    public ParameterInspector(String section) {
        this.section = section;
    }

    @Override
    public String inspect(Object object, String type, String... names) {
        Class<?> objectClass = object.getClass();
        StringBuilder result = new StringBuilder();
        result.append("<inspection-result xmlns=\"http://metawidget.org/inspection-result\"")
                .append(" xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\"")
                .append(" version=\"1.0\"")
                .append(" xsi:schemaLocation=\"http://metawidget.org/inspection-result ")
                .append("http://metawidget.org/xsd/inspection-result-1.0.xsd\">");
        result.append("<entity type=\"")
                .append(escapeXml(objectClass.getCanonicalName()))
                .append("\">");

        for (Field field : extractModelParameters(objectClass)) {
            if (section != null && !section.equals(getSection(field))) {
                continue;
            }

            StringBuilder property = new StringBuilder();
            property.append("<property name=\"")
                    .append(escapeXml(field.getName()))
                    .append("\"");

            String label = getDisplayName(field);
            if (!label.isEmpty()) {
                property.append(" label=\"")
                        .append(escapeXml(label))
                        .append("\"");
            }

            String description = getDescription(field);
            if (!description.isEmpty()) {
                property.append(" tooltip=\"")
                        .append(escapeXml(description))
                        .append("\"");
            }

            if (field.getType().isEnum()) {
                property.append(" lookup=\"");
                Object[] constants = field.getType().getEnumConstants();
                for (int i = 0; i < constants.length; i++) {
                    if (i > 0) {
                        property.append(',');
                    }
                    property.append(escapeXml(String.valueOf(constants[i])));
                }
                property.append("\"");
            }

            if (Boolean.class.equals(field.getType())) {
                property.append(" type=\"boolean\"");
            } else {
                property.append(" type=\"")
                        .append(escapeXml(field.getType().getCanonicalName()))
                        .append("\"");
            }
            property.append(" />");
            result.append(property);
        }

        return result.append("</entity></inspection-result>").toString();
    }

    /**
     * Matches the dependency inspector's parameter discovery rules.
     */
    public static List<Field> extractModelParameters(Class<?> modelClass) {
        List<Field> parameters = new ArrayList<>();
        for (Field field : modelClass.getDeclaredFields()) {
            field.setAccessible(true);
            if (field.isAnnotationPresent(GUIparameter.class)
                    || field.isAnnotationPresent(ModelParameter.class)) {
                parameters.add(field);
            }
        }
        return parameters;
    }

    private static String getDisplayName(Field field) {
        GUIparameter guiParameter = field.getAnnotation(GUIparameter.class);
        if (guiParameter != null && !guiParameter.name().isEmpty()) {
            return guiParameter.name();
        }

        ModelParameter modelParameter = field.getAnnotation(ModelParameter.class);
        if (modelParameter != null) {
            return modelParameter.name();
        }

        return "";
    }

    public static String getSection(Field field) {
        GUIparameter guiParameter = field.getAnnotation(GUIparameter.class);
        if (guiParameter != null) {
            return guiParameter.section();
        }

        ModelParameter modelParameter = field.getAnnotation(ModelParameter.class);
        if (modelParameter != null) {
            return modelParameter.section();
        }

        return "";
    }

    private static String getDescription(Field field) {
        GUIparameter guiParameter = field.getAnnotation(GUIparameter.class);
        if (guiParameter != null) {
            return guiParameter.description();
        }

        ModelParameter modelParameter = field.getAnnotation(ModelParameter.class);
        return modelParameter == null ? "" : modelParameter.description();
    }

    private static String escapeXml(String value) {
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }
}
