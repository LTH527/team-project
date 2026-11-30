package view;

import interface_adapter.signup.SignupController;
import interface_adapter.signup.SignupState;
import interface_adapter.signup.SignupViewModel;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingWorker;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.util.concurrent.ExecutionException;

public class SignupView extends JPanel
        implements PropertyChangeListener {

    private final SignupController signupController;

    private final JTextField usernameField = new JTextField(15);
    private final JPasswordField passwordField = new JPasswordField(15);
    private final JPasswordField repeatPasswordField =
            new JPasswordField(15);

    private final JLabel errorLabel = new JLabel("");
    private final JButton signupButton = new JButton("Sign Up");

    public SignupView(SignupController signupController,
                      SignupViewModel signupViewModel) {

        this.signupController = signupController;

        signupViewModel.addPropertyChangeListener(this);

        setLayout(new GridBagLayout());
        GridBagConstraints cell = new GridBagConstraints();
        cell.gridy = 0;
        cell.fill = GridBagConstraints.HORIZONTAL;
        cell.insets = new Insets(4, 8, 4, 8);
        addField("Username:", usernameField, cell);
        addField("Password:", passwordField, cell);
        addField("Repeat Password:", repeatPasswordField, cell);

        cell.gridx = 0;
        cell.gridwidth = 2;
        add(signupButton, cell);
        cell.gridy++;
        add(errorLabel, cell);

        signupButton.addActionListener(event -> submit());
    }

    private void addField(String title, JTextField field, GridBagConstraints cell) {
        JLabel label = new JLabel(title);
        label.setLabelFor(field);
        cell.gridx = 0;
        cell.weightx = 0;
        add(label, cell);
        cell.gridx = 1;
        cell.weightx = 1;
        add(field, cell);
        cell.gridy++;
    }

    private void submit() {
        if (!signupButton.isEnabled()) {
            return;
        }
        String username = usernameField.getText();
        String password = new String(passwordField.getPassword());
        String repeatPassword = new String(repeatPasswordField.getPassword());
        setFormEnabled(false);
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
                    errorLabel.setText("Sign-up was interrupted.");
                } catch (ExecutionException e) {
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
            errorLabel.setText(state.getSignupError());
        } else {
            errorLabel.setText("Signup successful!");
        }
    }
}
