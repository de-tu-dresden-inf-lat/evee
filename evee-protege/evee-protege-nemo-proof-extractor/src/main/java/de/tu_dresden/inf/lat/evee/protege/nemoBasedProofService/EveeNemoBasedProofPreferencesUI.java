package de.tu_dresden.inf.lat.evee.protege.nemoBasedProofService;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.File;
import java.util.Arrays;

import de.tu_dresden.inf.lat.evee.protege.abstractProofService.ui.AbstractEveeProofPreferencesUI;
import de.tu_dresden.inf.lat.evee.protege.tools.ui.UIUtilities;

public class EveeNemoBasedProofPreferencesUI extends AbstractEveeProofPreferencesUI implements ActionListener{

    public final static String PATH_LABEL_TEXT = "Path to Nemo executable";
    public final static String PATH_TEXT_FIELD_TOOL_TIP = "Currently used path to the Nemo executable";
    public final static String PATH_BROWSE_BUTTON_COMMAND = "PATH_BROWSE_COMMAND";
    public final static String PATH_BROWSE_BUTTON_TOOL_TIP = "Change path to the Nemo executable";
    public final static String MEASURE_LABEL_TEXT = "Proof generation method";
    public final static String MEASURE_TOOL_TIP = "For all Nemo services: a proof that is minimal in the derivation structure, or the one derivation that Nemo traces";

    private JTextField nemoPathTextField;
    private JComboBox<NemoProofMeasure> measureComboBox;
    
    public EveeNemoBasedProofPreferencesUI(){
        super();
        this.setNemoBasedProofPreferencesManager(new EveeNemoBasedProofPreferencesManager());
    }

    public void setNemoBasedProofPreferencesManager(EveeNemoBasedProofPreferencesManager proofPreferencesManager){
        super.setAbstractProofPreferencesManager(proofPreferencesManager);
    }

    @Override
    public void applyChanges() {
        saveActiveProofServices();
        ((EveeNemoBasedProofPreferencesManager)abstractProofPreferencesManager).saveNemoPath(nemoPathTextField.getText());
        ((EveeNemoBasedProofPreferencesManager)abstractProofPreferencesManager).saveMeasure(
                (NemoProofMeasure) measureComboBox.getSelectedItem());
    }

    @Override
    public void initialise() {
        // proof service checkboxes
       createUiElements();
       createAndFillHolderPanel();

        // one row per setting, so that the group label is aligned with the first row
       SwingUtilities.invokeLater(() -> {
            holderPanel.addSeparator();
            holderPanel.addGroup("Nemo:");
            EveeNemoBasedProofPreferencesManager manager = (EveeNemoBasedProofPreferencesManager) abstractProofPreferencesManager;
            JLabel nemoPathLabel = UIUtilities.createLabel(PATH_LABEL_TEXT);
            JLabel measureLabel = UIUtilities.createLabel(MEASURE_LABEL_TEXT);
            // equal widths, so that the field and the box start at the same position
            int labelWidth = Math.max(nemoPathLabel.getPreferredSize().width, measureLabel.getPreferredSize().width);
            for (JLabel label : Arrays.asList(nemoPathLabel, measureLabel))
                label.setPreferredSize(new Dimension(labelWidth, label.getPreferredSize().height));

            nemoPathTextField = new JTextField(25);
            nemoPathTextField.setText(manager.loadNemoPath());
            nemoPathTextField.setToolTipText(PATH_TEXT_FIELD_TOOL_TIP);

            JButton browsePathButton = new JButton("Browse");
            browsePathButton.setActionCommand(PATH_BROWSE_BUTTON_COMMAND);
            browsePathButton.setToolTipText(PATH_BROWSE_BUTTON_TOOL_TIP);
            browsePathButton.addActionListener(this);

            measureComboBox = new JComboBox<>(NemoProofMeasure.values());
            measureComboBox.setSelectedItem(manager.loadMeasure());
            measureComboBox.setToolTipText(MEASURE_TOOL_TIP);

            holderPanel.addGroupComponent(row(nemoPathLabel, nemoPathTextField, browsePathButton));
            holderPanel.addGroupComponent(row(measureLabel, measureComboBox));
       });
    }

    private static JPanel row(JComponent... components) {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
        for (JComponent component : components)
            row.add(component);
        return row;
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        switch (e.getActionCommand()){
            case PATH_BROWSE_BUTTON_COMMAND:
                changeNemoPath();
                break;
        }
    }

    private void changeNemoPath(){
        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setFileSelectionMode(JFileChooser.FILES_ONLY);
        int result = fileChooser.showOpenDialog(this);
        if (result == JFileChooser.APPROVE_OPTION){
            File file = fileChooser.getSelectedFile();
            nemoPathTextField.setText(file.getPath());
        }
    }
}
