package view;

import interface_adapter.signup.SignupController;
import interface_adapter.signup.SignupState;
import interface_adapter.signup.SignupViewModel;
import view.theme.AppTheme;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingWorker;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.util.concurrent.ExecutionException;

public class SignupView extends AccountFormPanel
        implements PropertyChangeListener {

    private final SignupController signupController;

    private final JTextField usernameField = new JTextField(15);
    private final JPasswordField passwordField = new JPasswordField(15);
    private final JPasswordField repeatPasswordField =
            new JPasswordField(15);

    private final JLabel errorLabel = AppTheme.label("", AppTheme.LOSS);
    private final JButton signupButton = new JButton("Sign Up");

    public SignupView(SignupController signupController,
                      SignupViewModel signupViewModel) {

        super("Sign Up");
        this.signupController = signupController;

        signupViewModel.addPropertyChangeListener(this);

        addField("Username:", usernameField);
        addField("Password:", passwordField);
        addField("Repeat Password:", repeatPasswordField);
        addSubmit(signupButton, errorLabel);

        signupButton.addActionListener(event -> submit());
    }

    private void submit() {
        if (!signupButton.isEnabled()) {
            return;
        }
        String username = usernameField.getText();
        String password = new String(passwordField.getPassword());
        String repeatPassword = new String(repeatPasswordField.getPassword());
        setFormEnabled(false);
        errorLabel.setForeground(AppTheme.MUTED);
        errorLabel.setText("Signing up...");

        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() {
                signupController.execute(username, password, repeatPassword);
                return null;
            }

            @Override
            protected void done() {
                try {
                    get();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    errorLabel.setForeground(AppTheme.LOSS);
                    errorLabel.setText("Sign-up was interrupted.");
                } catch (ExecutionException e) {
                    errorLabel.setForeground(AppTheme.LOSS);
                    errorLabel.setText("Unexpected sign-up error. Try logging in before retrying.");
                } finally {
                    setFormEnabled(true);
                }
            }
        }.execute();
    }

    private void setFormEnabled(boolean enabled) {
        usernameField.setEnabled(enabled);
        passwordField.setEnabled(enabled);
        repeatPasswordField.setEnabled(enabled);
        signupButton.setEnabled(enabled);
    }

    @Override
    public void propertyChange(PropertyChangeEvent event) {

        SignupState state = (SignupState) event.getNewValue();

        if (state.getSignupError() != null) {
            errorLabel.setForeground(AppTheme.LOSS);
            errorLabel.setText(state.getSignupError());
        } else {
            errorLabel.setForeground(AppTheme.GAIN);
            errorLabel.setText("Signup successful!");
        }
    }
}
