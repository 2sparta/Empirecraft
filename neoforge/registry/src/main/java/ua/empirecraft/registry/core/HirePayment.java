package ua.empirecraft.registry.core;

import java.util.List;
import java.util.function.ToIntFunction;
import java.util.function.ObjIntConsumer;

/** Count and debit exactly the same slots, including the off hand. */
public record HirePayment<T>(List<T> slots, ToIntFunction<T> value) {
    public int count() {
        return slots.stream().mapToInt(value).sum();
    }

    public void take(int amount, ObjIntConsumer<T> debit) {
        for (T stack : slots) {
            if (amount <= 0) break;
            int n = Math.min(value.applyAsInt(stack), amount);
            if (n > 0) debit.accept(stack, n);
            amount -= n;
        }
    }
}
