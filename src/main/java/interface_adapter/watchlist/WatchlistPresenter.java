package interface_adapter.watchlist;

import use_case.watchlist.WatchListOutputdata;
import use_case.watchlist.WatchlistOutputBoundary;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class WatchlistPresenter implements WatchlistOutputBoundary {

    private final WatchListViewModel viewModel;

    public WatchlistPresenter(WatchListViewModel viewModel){
        this.viewModel = viewModel;
    }

    @Override
    public void prepareSuccessView(WatchListOutputdata outputdata){
        viewModel.setStockWatchers(outputdata.getStockWatchers());
        viewModel.setErrorMessage(null);

        Map<String, Integer> directions;
        if(!outputdata.getChanges().isEmpty()){
            directions = new HashMap<>();
            viewModel.setChangesText(formatChanges(outputdata, directions));
        }
        else{
            directions = new HashMap<>(viewModel.getChangeDirections());
            directions.keySet().retainAll(outputdata.getStockWatchers());
            viewModel.setChangesText(retainLines(viewModel.getChangesText(), outputdata.getStockWatchers()));
        }

        viewModel.setChangeDirections(directions);
        viewModel.firePropertyChanged();
    }

    @Override
    public void prepareFailView(String errorMessage){
        viewModel.setErrorMessage(errorMessage);
        viewModel.firePropertyChanged();
    }

    private String formatChanges(WatchListOutputdata outputData, Map<String, Integer> directions) {
        StringBuilder message = new StringBuilder();

        for(WatchListOutputdata.Change change : outputData.getChanges()){
            if(change.hasError()){
                message.append(change.getStockWatcher()).append(": ").append(change.getErrorMessage());
            }
            else{
                directions.put(change.getStockWatcher(), (int) Math.signum(change.getPercentChange()));
                message.append(String.format("%s: %.2f (%+.2f%%)",change.getStockWatcher(),
                        change.getLatestPrice(),change.getPercentChange()));
            }
            message.append("\n");
        }
        return message.toString();
    }

    private String retainLines(String text, List<String> stockWatchers){
        StringBuilder retained = new StringBuilder();
        for(String line : text.split("\n")){
            String stockWatcher = line.split(":")[0];
            if(stockWatchers.contains(stockWatcher)){
                retained.append(line).append("\n");
            }
        }
        return retained.toString();
    }
}
