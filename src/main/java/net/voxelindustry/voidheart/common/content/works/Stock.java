package net.voxelindustry.voidheart.common.content.works;

import java.util.HashMap;
import java.util.Map;

/**
 * What crafts take their ingredients from: one hoard less what it holds back, or a member's own hoard first and their covenant's after it.
 */
public interface Stock<K>
{
    long count(K kind);

    /**
     * @return how many were taken
     */
    long extract(K kind, long amount);

    /**
     * @return what is had of each kind, for planning
     */
    Map<K, Long> view();

    /**
     * @return the stock less what is held back, which is never counted nor taken
     */
    static <K> Stock<K> holding(Stock<K> stock, Map<K, Long> held)
    {
        if (held.isEmpty())
            return stock;
        return new Stock<>()
        {
            @Override
            public long count(K kind)
            {
                return Ingredients.spare(stock.count(kind), held.getOrDefault(kind, 0L));
            }

            @Override
            public long extract(K kind, long amount)
            {
                return stock.extract(kind, Math.min(amount, count(kind)));
            }

            @Override
            public Map<K, Long> view()
            {
                var view = new HashMap<K, Long>();
                stock.view().forEach((kind, has) ->
                {
                    var spare = Ingredients.spare(has, held.getOrDefault(kind, 0L));
                    if (spare > 0)
                        view.put(kind, spare);
                });
                return view;
            }
        };
    }

    /**
     * @return the stock, counting into taken what is taken out of it
     */
    static <K> Stock<K> recording(Stock<K> stock, Map<K, Long> taken)
    {
        return new Stock<>()
        {
            @Override
            public long count(K kind)
            {
                return stock.count(kind);
            }

            @Override
            public long extract(K kind, long amount)
            {
                var out = stock.extract(kind, amount);
                if (out > 0)
                    taken.merge(kind, out, Long::sum);
                return out;
            }

            @Override
            public Map<K, Long> view()
            {
                return stock.view();
            }
        };
    }

    /**
     * @return the two stocks as one, taking from the first until it runs out
     */
    static <K> Stock<K> firstThen(Stock<K> first, Stock<K> then)
    {
        return new Stock<>()
        {
            @Override
            public long count(K kind)
            {
                return first.count(kind) + then.count(kind);
            }

            @Override
            public long extract(K kind, long amount)
            {
                var taken = first.extract(kind, amount);
                if (taken < amount)
                    taken += then.extract(kind, amount - taken);
                return taken;
            }

            @Override
            public Map<K, Long> view()
            {
                var view = new HashMap<>(first.view());
                then.view().forEach((kind, has) -> view.merge(kind, has, Long::sum));
                return view;
            }
        };
    }
}
