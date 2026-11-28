package com.devpath.execution;

import java.util.List;
import java.util.Map;

/** Inputs and expected stdout for submitted standalone programs. */
public final class DsaProblemCatalog {
    public record TestCase(String input, String expectedOutput) {}
    private static final Map<Long, List<TestCase>> CASES = Map.ofEntries(
        Map.entry(1L, List.of(
            new TestCase("4\n2 7 11 15\n9\n", "[0, 1]"),
            new TestCase("3\n3 2 4\n6\n", "[1, 2]"),
            new TestCase("2\n3 3\n6\n", "[0, 1]")
        )),
        Map.entry(2L, List.of(
            new TestCase("()[]{}\n", "true"),
            new TestCase("([)]\n", "false"),
            new TestCase("{[]}\n", "true")
        )),
        Map.entry(3L, List.of(
            new TestCase("1 2 4\n1 3 4\n", "[1, 1, 2, 3, 4, 4]"),
            new TestCase("1 3 5\n2 4 6\n", "[1, 2, 3, 4, 5, 6]")
        )),
        Map.entry(4L, List.of(
            new TestCase("abcabcbb\n", "3"),
            new TestCase("bbbbb\n", "1"),
            new TestCase("pwwkew\n", "3")
        )),
        Map.entry(5L, List.of(
            new TestCase("3 9 20 null null 15 7\n", "[[3], [9, 20], [15, 7]]"),
            new TestCase("1\n", "[[1]]")
        )),
        Map.entry(6L, List.of(
            new TestCase("1 2 5\n11\n", "3"),
            new TestCase("2\n3\n", "-1"),
            new TestCase("1\n0\n", "0")
        )),
        Map.entry(7L, List.of(
            new TestCase("3 3\n110\n010\n101\n", "3"),
            new TestCase("3 4\n1110\n1100\n0011\n", "2")
        )),
        Map.entry(8L, List.of(
            new TestCase("0 1 0 2 1 0 1 3 2 1 2 1\n", "6"),
            new TestCase("4 2 0 3 2 5\n", "9")
        )),
        Map.entry(9L, List.of(
            new TestCase("4\n", "2"),
            new TestCase("1\n", "1")
        )),
        Map.entry(10L, List.of(
            new TestCase("enqueue 1\nenqueue 2\ndequeue\n", "1")
        )),
        Map.entry(11L, List.of(
            new TestCase("5\n1 3 5 7 9\n7\n", "3"),
            new TestCase("3\n2 4 6\n5\n", "-1")
        )),
        Map.entry(12L, List.of(
            new TestCase("64 25 12 22 11\n", "11 12 22 25 64")
        )),
        Map.entry(13L, List.of(
            new TestCase("4 2 7 1 3\n3\n", "true"),
            new TestCase("4 2 7 1 3\n8\n", "false")
        )),
        Map.entry(14L, List.of(
            new TestCase("1 3 0 5 8 5\n2 4 6 7 9 9\n", "4")
        )),
        Map.entry(15L, List.of(
            new TestCase("leetcode\n", "l"),
            new TestCase("aabb\n", "-1")
        ))
    );

    private DsaProblemCatalog() {}

    public static List<TestCase> testsFor(long problemId) {
        List<TestCase> tests = CASES.get(problemId);
        if (tests == null) throw new IllegalArgumentException("Unknown DSA problem.");
        return tests;
    }
}
