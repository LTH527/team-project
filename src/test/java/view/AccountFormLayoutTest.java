package view;

import interface_adapter.login.LoginViewModel;
import org.junit.jupiter.api.Test;

import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import java.awt.Rectangle;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AccountFormLayoutTest {
    @Test
    void loginFieldsStayCenteredAndReadableAsTheWindowGrows() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            LoginView form = new LoginView(new LoginViewModel());
            JTextField field = Arrays.stream(form.getComponents())
                    .filter(JTextField.class::isInstance)
                    .map(JTextField.class::cast)
                    .findFirst().orElseThrow();

            form.setSize(480, 325);
            form.doLayout();
            Rectangle compact = field.getBounds();
            form.setSize(1440, 845);
            form.doLayout();

            assertEquals(field.getPreferredSize().width, compact.width);
            assertEquals(compact.width, field.getWidth());
            assertEquals(compact.x + (1440 - 480) / 2, field.getX());
            assertEquals(compact.y + (845 - 325) / 2, field.getY());
        });
    }
}
