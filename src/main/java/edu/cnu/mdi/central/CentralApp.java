package edu.cnu.mdi.central;

import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.SwingUtilities;

import edu.cnu.mdi.app.BaseMDIApplication;
import edu.cnu.mdi.central.view.AveragesView;
import edu.cnu.mdi.central.view.BeamView;
import edu.cnu.mdi.central.view.CrossView;
import edu.cnu.mdi.central.view.LevelsView;
import edu.cnu.mdi.central.view.OrbitalView;
import edu.cnu.mdi.central.view.RadialView;
import edu.cnu.mdi.central.view.SliceView;
import edu.cnu.mdi.desktop.Desktop;
import edu.cnu.mdi.ui.menu.MenuManager;
import edu.cnu.mdi.util.PropertyUtils;

/** MDI Central Potentials: bound states, orbitals and scattering of a particle in a potential that depends only on distance. */
public final class CentralApp extends BaseMDIApplication {

    private RadialView radial;
    private LevelsView levels;
    private AveragesView averages;
    private OrbitalView orbital;
    private SliceView slice;
    private CrossView cross;
    private BeamView beam;

    public CentralApp(Object... keyVals) {
        super(keyVals);
    }

    @Override
    protected void addInitialViews() {
        radial = new RadialView();
        levels = radial.createLevelsView();
        averages = radial.createAveragesView();
        orbital = radial.createOrbitalView();
        slice = radial.createSliceView();
        cross = radial.createCrossView();
        beam = radial.createBeamView();
        JMenu file = MenuManager.getInstance().getFileMenu();
        int place = 0;
        for (JMenuItem item : radial.fileItems()) {
            file.insert(item, place++);
        }
        file.insertSeparator(place);
        MenuManager.getInstance().addMenu(radial.labsMenu());
        // Once the desktop has its size.
        SwingUtilities.invokeLater(() -> SwingUtilities.invokeLater(this::arrange));
    }

    private void arrange() {
        int width = Desktop.getInstance().getWidth();
        int height = Desktop.getInstance().getHeight();
        int split = (int) (width * 0.62);
        int half = (int) (height * 0.6);
        radial.setBounds(0, 0, split, height);
        // Those that are behind to start with are the same size, so that nothing shows around the ones in front.
        levels.setBounds(split, 0, width - split, half);
        averages.setBounds(split, half, width - split, height - half);
        orbital.setBounds(split, 0, width - split, half);
        slice.setBounds(split, half, width - split, height - half);
        cross.setBounds(split, 0, width - split, half);
        beam.setBounds(split, half, width - split, height - half);
        levels.toFront();
        averages.toFront();
        radial.toFront();
    }

    @Override
    protected boolean exitOnClose() {
        return true;
    }

    public static void main(String[] args) {
        BaseMDIApplication.launch(() -> new CentralApp(
                PropertyUtils.TITLE, "MDI Central Potentials",
                PropertyUtils.FRACTION, 0.9));
    }
}
