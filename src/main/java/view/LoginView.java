package view;

import interface_adapter.login.LoginController;
import interface_adapter.login.LoginState;
import interface_adapter.login.LoginViewModel;
import view.theme.AppTheme;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;

public class LoginView extends AccountFormPanel
        implements PropertyChangeListener {

    private final LoginViewModel loginViewModel;

    private LoginController loginController;

    private Consumer<String> loginSuccessAction;

    private final JTextField usernameInputField =
            new JTextField(15);

    private final JPasswordField passwordInputField =
            new JPasswordField(15);

    private final JButton loginButton =
            new JButton("Log In");

    private final JLabel errorLabel =
            AppTheme.label("", AppTheme.LOSS);

    public LoginView(LoginViewModel loginViewModel) {
        super("Log In");
        this.loginViewModel = loginViewModel;
        this.loginViewModel.addPropertyChangeListener(this);

        addField("Username:", usernameInputField);
        addField("Password:", passwordInputField);
        addSubmit(loginButton, errorLabel);

        loginButton.addActionListener(event -> {
            if (loginController == null || !loginButton.isEnabled()) {
                return;
            }

            String username = usernameInputField.getText();
            String password = new String(
                    passwordInputField.getPassword());

            loginButton.setEnabled(false);
            errorLabel.setForeground(AppTheme.MUTED);
            errorLabel.setText("Logging in...");

            SwingWorker<Void, Void> worker = new SwingWorker<>() {

                @Override
                protected Void doInBackground() {
                    loginController.execute(username, password);
                    return null;
                }

                @Override
                protected void done() {
                    try {
                        get();
                    }
                    catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        errorLabel.setForeground(AppTheme.LOSS);
                        errorLabel.setText("Login was interrupted.");
                    }
                    catch (ExecutionException e) {
                        errorLabel.setForeground(AppTheme.LOSS);
                        errorLabel.setText("An unexpected login error occurred.");
                    }
                    catch (java.util.concurrent.CancellationException e) {
                        errorLabel.setForeground(AppTheme.LOSS);
                        errorLabel.setText("Login was cancelled.");
                    }
                    finally {
                        loginButton.setEnabled(true);
                    }
                }
            };

            worker.execute();
        });
    }

    public void setLoginController(
            LoginController loginController) {
        this.loginController = loginController;
    }

    public void setLoginSuccessAction(
            Consumer<String> action) {
        this.loginSuccessAction = action;
    }

    public void resetLoginForm() {
        usernameInputField.setText("");
        passwordInputField.setText("");
        errorLabel.setText("");
        errorLabel.setForeground(AppTheme.LOSS);
        loginButton.setEnabled(true);
    }


    @Override
    public void propertyChange(PropertyChangeEvent evt) {
        if (SwingUtilities.isEventDispatchThread()) {
            updateLoginView();
        }
        else {
            SwingUtilities.invokeLater(this::updateLoginView);
        }
    }

    private void updateLoginView() {
        LoginState state = loginViewModel.getState();

        if (state.getLoginError() != null) {
            errorLabel.setForeground(AppTheme.LOSS);
            errorLabel.setText(state.getLoginError());
        }
        else {
            errorLabel.setForeground(AppTheme.GAIN);
            errorLabel.setText(
                    "Login successful! Welcome, "
                            + state.getUsername() + "!");

            passwordInputField.setText("");

            if (loginSuccessAction != null) {
                loginSuccessAction.accept(state.getUsername());
            }
        }
    }
}
