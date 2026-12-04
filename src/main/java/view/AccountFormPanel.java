package view;

import view.theme.AppTheme;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;

abstract class AccountFormPanel extends JPanel {
    private final GridBagConstraints cell = new GridBagConstraints();

    AccountFormPanel(String title) {
        super(new GridBagLayout());
        setBackground(AppTheme.BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(18, 20, 16, 20));

        cell.gridx = 0;
        cell.gridy = 0;
        cell.gridwidth = 2;
        cell.fill = GridBagConstraints.HORIZONTAL;
        cell.anchor = GridBagConstraints.LINE_START;
        cell.insets = new Insets(0, 0, 14, 0);
        add(AppTheme.heading(title), cell);
    }

    final void addField(String text, JTextField input) {
        JLabel label = AppTheme.label(text, AppTheme.MUTED);
        label.setLabelFor(input);
        cell.gridx = 0;
        cell.gridy++;
        cell.gridwidth = 1;
        cell.weightx = 0;
        cell.insets = new Insets(0, 0, 10, 12);
        add(label, cell);

        AppTheme.field(input);
        cell.gridx = 1;
        cell.weightx = 1;
        cell.insets = new Insets(0, 0, 10, 0);
        add(input, cell);
    }

    final void addSubmit(JButton submit, JLabel status) {
        AppTheme.button(submit);
        cell.gridy++;
        cell.fill = GridBagConstraints.NONE;
        add(submit, cell);

        cell.gridx = 0;
        cell.gridy++;
        cell.gridwidth = 2;
        cell.weighty = 1;
        cell.fill = GridBagConstraints.HORIZONTAL;
        cell.anchor = GridBagConstraints.FIRST_LINE_START;
        cell.insets = new Insets(0, 0, 0, 0);
        add(status, cell);
    }
}
