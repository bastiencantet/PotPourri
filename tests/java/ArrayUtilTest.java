import com.intellij.util.ArrayUtil;
import com.intellij.util.ArrayUtilRt;
import java.util.Arrays;
import java.util.List;

public final class ArrayUtilTest {
    public static void main(String[] args) {
        check(ArrayUtil.EMPTY_BYTE_ARRAY.length == 0
                && ArrayUtil.EMPTY_BYTE_ARRAY == ArrayUtilRt.EMPTY_BYTE_ARRAY, "Shared empty byte array");
        check(ArrayUtil.EMPTY_OBJECT_ARRAY.length == 0
                && ArrayUtil.EMPTY_OBJECT_ARRAY == ArrayUtilRt.EMPTY_OBJECT_ARRAY, "Shared empty object array");
        check(ArrayUtil.EMPTY_STRING_ARRAY.length == 0
                && ArrayUtil.EMPTY_STRING_ARRAY == ArrayUtilRt.EMPTY_STRING_ARRAY, "Shared empty string array");

        var input = new String[]{"first", "second"};
        var appended = ArrayUtil.append(input, "third", String.class);
        check(Arrays.equals(appended, new String[]{"first", "second", "third"}), "Append preserves order");
        check(Arrays.equals(input, new String[]{"first", "second"}), "Append preserves its input");
        CharSequence[] widened = ArrayUtil.append(input, null, CharSequence.class);
        check(widened.getClass() == CharSequence[].class
                && Arrays.equals(widened, new CharSequence[]{"first", "second", null}), "Explicit component type");
        check(Arrays.equals(ArrayUtil.append(ArrayUtil.EMPTY_STRING_ARRAY, "only", String.class),
                new String[]{"only"}), "Append to an empty array");
        rejectsNullAppendArguments(() -> ArrayUtil.append(null, "value", String.class));
        rejectsNullAppendArguments(() -> ArrayUtil.append(input, "value", null));

        check(ArrayUtil.isEmpty(null) && ArrayUtil.isEmpty(ArrayUtil.EMPTY_OBJECT_ARRAY)
                && !ArrayUtil.isEmpty(new Object[]{null}), "Empty and null arrays");
        check("first".equals(ArrayUtil.getFirstElement(input)) && ArrayUtil.getFirstElement(null) == null
                && ArrayUtil.getFirstElement(ArrayUtil.EMPTY_STRING_ARRAY) == null, "First element or null");

        var values = Arrays.asList("first", null, "third");
        check(Arrays.equals(ArrayUtil.toStringArray(values), new String[]{"first", null, "third"}),
                "ArrayUtil conversion preserves order and null elements");
        check(Arrays.equals(ArrayUtilRt.toStringArray(values), new String[]{"first", null, "third"}),
                "ArrayUtilRt conversion preserves order and null elements");
        check(ArrayUtil.toStringArray(List.of()) == ArrayUtil.EMPTY_STRING_ARRAY
                && ArrayUtilRt.toStringArray(null) == ArrayUtilRt.EMPTY_STRING_ARRAY,
                "Empty conversions reuse the string array");
    }

    private static void rejectsNullAppendArguments(Runnable operation) {
        try {
            operation.run();
        } catch (IllegalArgumentException expected) {
            return;
        }
        throw new AssertionError("Append must reject null array or component type");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
