package edu.cnu.mdi.central.view;

import java.awt.BorderLayout;
import java.awt.Component;

import javax.swing.BorderFactory;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;

import edu.cnu.mdi.central.model.Cloud;
import edu.cnu.mdi.util.PropertyUtils;
import edu.cnu.mdi.view.AbstractViewInfo;
import edu.cnu.mdi.view.BaseView;

/** The state in a plane through the center. */
public final class SliceView extends BaseView {

    private static final long serialVersionUID = 1L;

    private final transient OrbitalScene scene;
    final SlicePanel slice;
    final JComboBox<Cloud.Plane> plane = new JComboBox<>(Cloud.Plane.values());
    private boolean loading;

    SliceView(Workbench bench, OrbitalScene scene) {
        super(PropertyUtils.TITLE, "Slice",
                PropertyUtils.WIDTH, 480,
                PropertyUtils.HEIGHT, 400,
                PropertyUtils.USECONTAINER, false,
                PropertyUtils.VISIBLE, true);
        this.scene = scene;
        slice = new SlicePanel(bench, scene);
        JPanel choice = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 6, 2));
        choice.add(new JLabel("Plane"));
        choice.add(plane);
        JPanel north = new JPanel(new BorderLayout());
        north.setBorder(BorderFactory.createEmptyBorder(2, 4, 2, 4));
        north.add(choice, BorderLayout.CENTER);
        north.add(getInfoButton(), BorderLayout.EAST);
        add(north, BorderLayout.NORTH);
        add(slice, BorderLayout.CENTER);
        addViewPopupTrigger(slice);
        plane.addActionListener(e -> {
            if (!loading) {
                scene.setPlane((Cloud.Plane) plane.getSelectedItem());
            }
        });
        scene.addView(this::update, () -> Sight.of(this));
    }

    private void update() {
        loading = true;
        plane.setSelectedItem(scene.plane());
        loading = false;
        slice.update();
    }

    @Override
    public AbstractViewInfo getViewInfo() {
        return new SliceViewInfo();
    }

    @Override
    public Component getImageComponent() {
        return slice;
    }
}
