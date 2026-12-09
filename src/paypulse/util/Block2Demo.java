package paypulse.util;

import java.util.HashMap;

// Items 4, 5, 6, 7 ke chhote demos. Viva mein ek-ek method chala ke dikha sakte ho.
public class Block2Demo {

    // Item 4: jagged array
    public static void jaggedArray() {
        int[][] flagsPerUser = new int[3][];
        flagsPerUser[0] = new int[]{2, 1};
        flagsPerUser[1] = new int[]{3};
        flagsPerUser[2] = new int[]{1, 1, 2, 3};
        for (int i = 0; i < flagsPerUser.length; i++) {
            int total = 0;
            for (int v : flagsPerUser[i]) total += v;
            System.out.println("User " + i + " flags=" + flagsPerUser[i].length + " total risk=" + total);
        }
    }

    // Item 5: String methods
    public static void stringMethods() {
        String filter = "risk>=2";
        if (filter.startsWith("risk") && filter.contains(">=")) {
            String[] parts = filter.split(">=");
            System.out.println(parts[0] + " ka min = " + parts[1]);
        }
        System.out.println("HIGH".equalsIgnoreCase("high"));
        System.out.println("apple".compareTo("banana"));
        System.out.println(String.join(", ", "A", "B", "C"));
        System.out.println("-".repeat(20));
    }

    // Item 6: StringBuilder + wrapper classes + autoboxing
    public static void builderAndWrappers() {
        StringBuilder sb = new StringBuilder();
        for (String u : new String[]{"a@upi", "b@upi", "c@upi"}) sb.append(u).append(", ");
        sb.setLength(sb.length() - 2);                         // aakhri ", " hatao
        System.out.println(sb);
        int threshold = Integer.parseInt("3");                 // String -> int
        System.out.println("threshold=" + threshold + " max=" + Integer.MAX_VALUE);
        HashMap<String, Integer> counts = new HashMap<>();
        counts.put("a@upi", 2);                                // autoboxing: int -> Integer
        int c = counts.get("a@upi");                           // unboxing: Integer -> int
        System.out.println("count=" + c);
    }

    // Item 7: multi-catch + finally
    public static void multiCatch() {
        try {
            int[] arr = new int[2];
            arr[Integer.parseInt("5")] = 1;                    // index 5 exist nahi karta
        } catch (ArrayIndexOutOfBoundsException | NumberFormatException e) {
            System.out.println("Error: " + e.getMessage());
        } finally {
            System.out.println("finally: hamesha chalta hai");
        }
    }
}
