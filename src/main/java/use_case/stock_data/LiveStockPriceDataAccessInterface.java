package use_case.stock_data;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.function.BiConsumer;

/**
 * Provides current prices and live trade updates for stock tickers.
 */
public interface LiveStockPriceDataAccessInterface extends AutoCloseable {
    BigDecimal getCurrentPrice(String ticker) throws IOException;

    Subscription subscribe(
            String ticker,
            BiConsumer<String, BigDecimal> priceUpdateListener);

    Subscription addPriceUpdateListener(
            BiConsumer<String, BigDecimal> priceUpdateListener);

    @Override
    void close();

    interface Subscription extends AutoCloseable {
        @Override
        void close();
    }
}
