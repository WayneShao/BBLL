package com.xx.blbl.ui.view.interaction;

import com.xx.blbl.model.interaction.InteractionVariableModel;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Pure numeric evaluator behind the interactive-video overlay.
 *
 * <p>The shipped class carried this logic inline, compiled from Kotlin and
 * expressed through obfuscated string helpers, {@code TextUtils.isEmpty} and a
 * shared rounding facade.  The rules are kept byte-for-byte, including the
 * parts that look wrong:</p>
 *
 * <ul>
 *   <li>a condition with no recognised operator, no matching variable, or a
 *       non-numeric right-hand side is <em>satisfied</em>;</li>
 *   <li>splitting keeps empty leading/trailing fields, so {@code "hp>="}
 *       yields an empty right-hand side and therefore {@code true};</li>
 *   <li>an action is {@code target=expression}; an unparsable expression
 *       assigns {@code 0};</li>
 *   <li>the visible-variable line-break test indexes <em>all</em> variables
 *       while counting only the visible ones, so a hidden variable in the
 *       middle leaves a trailing {@code '\n'}.</li>
 * </ul>
 *
 * <p>Keeping this Android-free makes it directly testable on a desktop JVM.
 * {@link InteractionVideoHandleView} only forwards to it.</p>
 */
final class InteractionEvaluator {

    /** Numeric literals accepted by the shipped evaluator (no exponent form). */
    private static final Pattern NUMBER = Pattern.compile("^([-+])?\\d+(\\.\\d+)?$");

    /** Full-width colon used between a variable name and its value. */
    private static final char NAME_VALUE_SEPARATOR = '\uFF1A';

    private InteractionEvaluator() {
    }

    /** Finds the first variable whose v2 id equals {@code id}. */
    static InteractionVariableModel findVariable(List<InteractionVariableModel> variables, String id) {
        for (InteractionVariableModel variable : variables) {
            if (Objects.equals(variable.getId_v2(), id)) {
                return variable;
            }
        }
        return null;
    }

    /**
     * Evaluates one choice condition such as {@code "hp>=10"}.
     *
     * @return {@code true} when the condition is absent, unparsable, refers to
     *         an unknown variable, or is numerically satisfied.
     */
    static boolean matches(String condition, List<InteractionVariableModel> variables) {
        if (condition == null) {
            return true;
        }
        String operator;
        if (condition.contains(">=")) {
            operator = ">=";
        } else if (condition.contains("<=")) {
            operator = "<=";
        } else if (condition.contains("==")) {
            operator = "==";
        } else if (condition.contains("<")) {
            operator = "<";
        } else if (condition.contains(">")) {
            operator = ">";
        } else {
            return true;
        }
        List<String> parts = split(condition, operator);
        if (parts.size() <= 1) {
            return true;
        }
        InteractionVariableModel variable = findVariable(variables, parts.get(0));
        if (variable == null) {
            return true;
        }
        String right = parts.get(1);
        if (!isNumber(right)) {
            return true;
        }
        float expected = Float.parseFloat(right);
        float actual = variable.getValue();
        switch (operator) {
            case ">=":
                return actual >= expected;
            case "<=":
                return actual <= expected;
            case "==":
                return actual == expected;
            case "<":
                return actual < expected;
            default:
                return actual > expected;
        }
    }

    /**
     * Applies a native action, which may hold several {@code ';'}-separated
     * assignments, in order.
     */
    static void applyAll(String actions, List<InteractionVariableModel> variables) {
        if (actions == null) {
            return;
        }
        if (!actions.contains(";")) {
            apply(actions, variables);
            return;
        }
        for (String action : split(actions, ";")) {
            apply(action, variables);
        }
    }

    /** Applies one {@code target=expression} assignment. */
    static void apply(String action, List<InteractionVariableModel> variables) {
        if (action == null || action.length() == 0) {
            return;
        }
        int separator = action.indexOf('=');
        if (separator < 0) {
            return;
        }
        String target = action.substring(0, separator);
        String expression = action.substring(separator + 1);
        float value = evaluate(expression, variables);
        for (InteractionVariableModel variable : variables) {
            if (Objects.equals(variable.getId_v2(), target)) {
                variable.setValue(value);
            }
        }
    }

    /**
     * Evaluates the right-hand side of an action.  The first of
     * {@code + - * /} that appears after position zero wins; anything else is
     * either a literal or an error that resolves to {@code 0}.
     */
    private static float evaluate(String expression, List<InteractionVariableModel> variables) {
        char[] operators = {'+', '-', '*', '/'};
        for (char operator : operators) {
            if (expression.indexOf(operator) > 0) {
                List<String> parts = split(expression, String.valueOf(operator));
                if (parts.size() <= 1) {
                    return 0.0f;
                }
                InteractionVariableModel variable = findVariable(variables, parts.get(0));
                String right = parts.get(1);
                if (variable == null || !isNumber(right)) {
                    return 0.0f;
                }
                float operand = Float.parseFloat(right);
                switch (operator) {
                    case '+':
                        return variable.getValue() + operand;
                    case '-':
                        return variable.getValue() - operand;
                    case '*':
                        return variable.getValue() * operand;
                    default:
                        return variable.getValue() / operand;
                }
            }
        }
        return isNumber(expression) ? Float.parseFloat(expression) : 0.0f;
    }

    /** Builds the multi-line debug readout shown over the video. */
    static String describe(List<InteractionVariableModel> variables) {
        int visible = 0;
        for (InteractionVariableModel variable : variables) {
            if (variable.is_show() == 1) {
                visible++;
            }
        }
        StringBuilder text = new StringBuilder();
        int index = 0;
        for (InteractionVariableModel variable : variables) {
            int next = index + 1;
            if (variable.is_show() == 1) {
                text.append(variable.getName()).append(NAME_VALUE_SEPARATOR).append(variable.getValue());
                if (index != visible - 1) {
                    text.append('\n');
                }
            }
            index = next;
        }
        return text.toString();
    }

    /**
     * Maps a question choice from edge coordinates onto the current video
     * rectangle, exactly like the shipped overlay.
     *
     * @return {@code {left, top}} margins in pixels
     */
    static int[] position(int x, int y, int videoWidth, int videoHeight, int deviceWidth, int deviceHeight) {
        double videoAspect = ((double) videoWidth * 1.0d) / ((double) videoHeight * 1.0d);
        double deviceWidthValue = ((double) deviceWidth) * 1.0d;
        double deviceHeightValue = ((double) deviceHeight) * 1.0d;
        int[] position = {x, y};
        if (deviceWidthValue / deviceHeightValue >= videoAspect) {
            double scale = deviceHeightValue / (((double) videoHeight) * 1.0d);
            position[0] = round(
                    ((deviceWidthValue - (((double) videoWidth) * scale)) / 2.0d) + (((double) x) * scale));
            position[1] = (int) (((double) (videoHeight - y)) * scale);
        } else {
            double scale = deviceWidthValue / (((double) videoWidth) * 1.0d);
            position[0] = round(((double) x) * scale);
            position[1] = (int) (((deviceHeightValue - (((double) videoHeight) * scale)) / 2.0d)
                    + (((double) (videoHeight - y)) * scale));
        }
        return position;
    }

    /** {@code a.a.o(double)} from the shipped build, including its clamping. */
    static int round(double value) {
        if (Double.isNaN(value)) {
            throw new IllegalArgumentException("Cannot round NaN value.");
        }
        if (value > 2147483647d) {
            return Integer.MAX_VALUE;
        }
        if (value < -2147483648d) {
            return Integer.MIN_VALUE;
        }
        return (int) Math.round(value);
    }

    /** Kotlin's literal {@code split}: all fields, including empty edges. */
    private static List<String> split(String value, String separator) {
        List<String> parts = new ArrayList<>();
        if (separator.length() == 0) {
            parts.add(value);
            return parts;
        }
        int start = 0;
        int index = value.indexOf(separator, start);
        while (index != -1) {
            parts.add(value.substring(start, index));
            start = index + separator.length();
            index = value.indexOf(separator, start);
        }
        parts.add(value.substring(start));
        return parts;
    }

    private static boolean isNumber(String value) {
        return value != null && value.length() > 0 && NUMBER.matcher(value).matches();
    }
}
