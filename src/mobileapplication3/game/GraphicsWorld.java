// SPDX-License-Identifier: GPL-3.0-or-later

package mobileapplication3.game;

import at.emini.physics2D.*;
import at.emini.physics2D.util.FXUtil;
import at.emini.physics2D.util.FXVector;
import mobileapplication3.MGStructsCommon;
import mobileapplication3.platform.Logger;
import mobileapplication3.platform.Mathh;
import mobileapplication3.platform.ui.Graphics;
import mobileapplication3.platform.ui.Image;
import mobileapplication3.ui.GraphicsUtils;
import utils.MobappGameSettings;

import java.util.Random;
import java.util.Vector;

/**
 *
 * @author vipaol
 */
public class GraphicsWorld extends World {
    public static final int THICKNESS_BODIES = 10;
    public static final int THICKNESS_LANDSCAPE = 24;
    public static int DEFAULT_LANDSCAPE_COLOR = 0x4444ff;
    private static final int BIG_SCREEN_SIDE = 480;
    private static final int CAR_COLLISION_LAYER = MGStructsCommon.COLLISION_LAYER_CAR;

    public int colBg = 0x000000;
    public int colLandscape = DEFAULT_LANDSCAPE_COLOR;
    public int colBarrier = 0xFF3333;
    int colBodies = 0xffffff;
    int currColBg;
    int currColWheel;
    int currColLandscape;
    int currColBarrier;
    int currColBodies;

    public static int scWidth = 200;
    private int halfScWidth = scWidth/2;
    public static int scHeight = 200;
    private int scMinSide = Math.min(scWidth, scHeight);

    public boolean removeBodies = true;
    private boolean betterGraphics, bg, legacyDrawingMethod;
    public static boolean bgOverride = false;
    private int bgLineStep = scMinSide / 3;
    private int bgLineThickness;
    public int bgXOffset = 0;

    public int cameraRotationMode = MobappGameSettings.CAMERA_ROTATION_DEFAULT_VALUE;
    private int camCos = 1000;
    private int camSin = 0;
    private double smoothedCamRotation = 0;

    int zoomOutBase = 0;
    int zoomOut = 100;
    int offsetX = 0;
    int offsetY = 0;
    public int camOffsetX;
    public int camOffsetY;
    public int viewField;

    public int carX = 0;
    public int carY = 0;
    private GameplayCanvas game = null;
    public Body carbody;
    public Body leftWheel;
    public Body rightWheel;
    private Joint leftjoint;
    private Joint rightjoint;

    // list of all bodies car touched (for falling platforms)
    public Vector waitingForDynamic = new Vector();
    long prevBodyTickTime = System.currentTimeMillis();
    public int barrierX = Integer.MIN_VALUE;
    public int lowestY;

    private int[] polylineXBuf = new int[512];
    private int[] polylineYBuf = new int[512];

    public GraphicsWorld() {
        readSettings();
        resetColors();
        getLandscape().getBody().addCollisionLayer(MGStructsCommon.COLLISION_LAYER_GROUND);
    }

    public GraphicsWorld(World w) {
        super(w);
        readSettings();
        resetColors();
        getLandscape().getBody().addCollisionLayer(MGStructsCommon.COLLISION_LAYER_GROUND);
    }

    private void readSettings() {
        bg = bgOverride;
        try {
            currColLandscape = colLandscape = MobappGameSettings.getLandscapeColor();
            bg = bg || MobappGameSettings.isBGEnabled(false);
            legacyDrawingMethod = MobappGameSettings.isLegacyDrawingMethodEnabled(false);
            cameraRotationMode = MobappGameSettings.getCameraRotationMode();
        } catch (Throwable ex) {
            Logger.log(ex);
        }
        if (bg) {
            colBg = 0x150031;
        }
    }

    public void resetColors() {
        if (DebugMenu.whatTheGame) {
            currColWheel = 0x888888;
            colBg = 0x001155;
            colBodies = 0x555555;
        }
        currColWheel = colBg;
        currColBg = colBg;
        currColBodies = colBodies;
        currColLandscape = colLandscape;
        currColBarrier = colBarrier;
    }

    public void setGame(GameplayCanvas game) {
        this.game = game;
    }

    public void removeBody(Body body) {
        if (body == leftWheel) {
            Logger.log("Deleting leftWheel...");
        } else if (body == carbody) {
            Logger.log("Deleting carbody...");
        } else if (body == rightWheel) {
            Logger.log("Deleting rightWheel...");
        }
        super.removeBody(body);
    }

    public void cleanWorld() {
        Constraint[] constraints = getConstraints();
        while (getConstraintCount() > 0) {
            removeConstraint(constraints[0]);
        }
        rmAllBodies();
        rmLandscapeSegments();
        barrierX = Integer.MIN_VALUE;
    }
    private void rmLandscapeSegments() {
        Landscape landscape = getLandscape();
        while (landscape.segmentCount() > 0) {
            landscape.removeSegment(0);
        }
    }

    private void rmAllBodies() {
        Body[] bodies = getBodies();
        while (getBodyCount() > 0) {
            removeBody(bodies[0]);
        }
        leftWheel = null;
        carbody = null;
        rightWheel = null;
    }

    public void addCar(int spawnX, int spawnY, int ang2FX) {
        carX = spawnX;
        carY = spawnY;
        int carBodyLength = 240;
        int carBodyHeight = 40;
        int wheelRadius = 40;
        Shape carbodyShape;
        Shape wheelShape;

        carbodyShape = Shape.createRectangle(carBodyLength, carBodyHeight);
        carbodyShape.setMass(1);
        carbodyShape.setFriction(0);
        carbodyShape.setElasticity(100);
        carbodyShape.correctCentroid();
        carbody = new Body(spawnX, spawnY, carbodyShape, true);
        carbody.setRotation2FX(ang2FX);

        int ang = (int) (ang2FX * 360L / FXUtil.TWO_PI_2FX) + 1;

        wheelShape = Shape.createCircle(wheelRadius);
        wheelShape.setElasticity(100);
        wheelShape.setFriction(0);
        wheelShape.setMass(2);
        wheelShape.correctCentroid();
        int lwX = spawnX - (carBodyLength / 2 - wheelRadius - 2) * Mathh.cos(ang) / 1000;
        int lwY = spawnY + wheelRadius / 2 - (carBodyLength / 2 - wheelRadius) * Mathh.sin(ang) / 1000;
        int rwX = spawnX + (carBodyLength / 2 - wheelRadius + 2) * Mathh.cos(ang) / 1000;
        int rwY = spawnY + wheelRadius / 2 + (carBodyLength / 2 - wheelRadius) * Mathh.sin(ang) / 1000;
        leftWheel = new Body(lwX, lwY, wheelShape, true);
        rightWheel = new Body(rwX, rwY, wheelShape, true);

        super.removeBody(carbody);
        super.removeBody(leftWheel);
        super.removeBody(rightWheel);

        addBody(carbody);
        carbody.addCollisionLayer(CAR_COLLISION_LAYER);
        addBody(leftWheel);
        leftWheel.addCollisionLayer(CAR_COLLISION_LAYER);
        addBody(rightWheel);
        rightWheel.addCollisionLayer(CAR_COLLISION_LAYER);

        leftjoint = new Joint(carbody, leftWheel, FXVector.newVector(-carBodyLength / 2 + wheelRadius - 2, wheelRadius * 2 / 3), FXVector.newVector(0, 0), false);
        rightjoint = new Joint(carbody, rightWheel, FXVector.newVector(carBodyLength / 2 - wheelRadius + 2, wheelRadius * 2 / 3), FXVector.newVector(0, 0), false);
        addConstraint(leftjoint);
        addConstraint(rightjoint);

        bgXOffset = spawnX;
        endlessWorldShift = 0;
        endlessBackgroundStartX = spawnX;
    }

    public void destroyCar() {
        removeConstraint(leftjoint);
        removeConstraint(rightjoint);
        leftWheel.removeCollisionLayer(CAR_COLLISION_LAYER);
        carbody.removeCollisionLayer(CAR_COLLISION_LAYER);
        rightWheel.removeCollisionLayer(CAR_COLLISION_LAYER);
        int forceFX = -FXUtil.ONE_FX * 500;
        leftWheel.applyMomentum(new FXVector(-forceFX, forceFX));
        rightWheel.applyMomentum(new FXVector(forceFX, forceFX));
        leftWheel.shape().setElasticity(100);
        carbody.shape().setElasticity(100);
        getLandscape().getShape().setElasticity(200);
    }

    public void tickCustomBodies() {
        int diffTime = (int) (System.currentTimeMillis() - prevBodyTickTime);
        // ticking timers on each body car touched and set it as dynamic
        // for falling platforms
        for (int i = 0; i < waitingForDynamic.size(); i++) {
            try {
                Body body = (Body) waitingForDynamic.elementAt(i);
                MUserData userData = (MUserData) body.getUserData();
                userData.setFallDelay(userData.getFallDelay() - diffTime);
                if (userData.getFallDelay() <= 0) {
                    userData.setFallDelay(Integer.MIN_VALUE);
                    body.setDynamic(true);
                    if (userData.getVx() != 0 || userData.getVy() != 0) {
                        body.velocityFX().assignFX(FXUtil.toFX(userData.getVx()), FXUtil.toFX(userData.getVy()));
                    }
                    if (userData.getVa() != 0) {
                        body.angularVelocity2FX((int) ((long) userData.getVa() * FXUtil.TWO_PI_2FX / 360));
                    }
                    waitingForDynamic.removeElementAt(i);
                }
            } catch (ArrayIndexOutOfBoundsException ignored) { }
        }
        // removing all that fell out the world or got too left
        if (removeBodies) {
            for (int i = 0; i < getBodyCount(); i++) {
                if (viewField < 100) {
                    break; // Hack to not remove bodies until the correct screen size is set. Needs a proper fix
                }
                Body[] bodies = getBodies();
                Body body = bodies[i];
                if (body.positionFX().xAsInt() < barrierX || body.positionFX().yAsInt() > lowestY + 2000) {
                    if (body != carbody && body != leftWheel && body != rightWheel) {
                        removeBody(body);
                    }
                }
            }
        }
        prevBodyTickTime = System.currentTimeMillis();
    }

    public void setWheelColor(int color) {
        currColWheel = color;
    }

    public void drawWorld(Graphics g, int[][] structuresData, int structureRingBufferOffset, int structureCount) {
        // fill background
        g.setColor(currColBg);
        g.fillRect(0, 0, scWidth, scHeight);
        try {
            carX = carbody.positionFX().xAsInt();
            carY = carbody.positionFX().yAsInt();

            // zooming and moving virtual camera
            calcZoomOut();
            calcOffset();

            drawBg(g);
            if (MobappGameSettings.RGBMode) {
                currColLandscape = MobappGameSettings.getLandscapeColor();
            }
            drawBarrier(g);
            if (structuresData != null && !legacyDrawingMethod && cameraRotationMode == MobappGameSettings.CAMERA_ROTATION_STATIC) {
                try {
                    drawLandscape(g, structuresData, structureRingBufferOffset, structureCount);
                } catch (Exception ex) {
                    Logger.log(ex);
                }
            } else {
                drawLandscape(g);
            }
            drawBodies(g); // draw all bodies, excluding car wheels
            drawCar(g); // draw car wheels
            //drawConstraints(g); // don't draw constraints
        } catch (NullPointerException ex) {
            int l = scWidth * 2 / 3;
            int h = scHeight / 24;
            g.drawRect(scWidth / 2 - l / 2, scHeight * 2 / 3, l, h);
            g.fillRect(scWidth / 2 - l / 2, scHeight * 2 / 3, l/5, h);
            Logger.log(ex);
        }
        //g.fillTriangle(xToPX(carX+viewField/2-10), 0, xToPX(carX+viewField/2), scHeight, xToPX(carX+viewField/2+10), 0);
    }

    private void drawBarrier(Graphics g) {
        if (barrierX == Integer.MIN_VALUE) {
            return;
        }

        int topY = -WorldGen.BARRIER_H2;
        int worldBottomY = WorldGen.BARRIER_H2;

        int x1 = xToPX(barrierX, topY);
        int y1 = yToPX(barrierX, topY);
        int x2 = xToPX(barrierX, worldBottomY);
        int y2 = yToPX(barrierX, worldBottomY);

        if (Math.min(x1, x2) > scWidth || Math.max(x1, x2) < 0) {
            return;
        }

        int color = currColBarrier;
        if (MobappGameSettings.RGBMode) {
            color = GraphicsUtils.shiftHue(currColLandscape, System.currentTimeMillis() * 360 / 10000 % 360);
        }
        g.setColor(color);
        drawLine(g, x1, y1, x2, y2, THICKNESS_LANDSCAPE * 2);

        if (cameraRotationMode == MobappGameSettings.CAMERA_ROTATION_STATIC) {
            int barrierPx = xToPX(barrierX, carY);
            if (barrierPx > 0) {
                g.setColor(GraphicsUtils.dimColor(color, 30));
                g.fillRect(0, 0, barrierPx, scHeight);
            }
        }
    }

    private void drawBg(Graphics g) {
        if (WorldGen.isEnabled && game != null) {
            drawEndlessBiomeBackground(g);
            return;
        }

        if (bg) {
            int sunR = Math.min(scWidth, scHeight) / 4;
            int sunCenterY = scHeight - scHeight * 3 / 5;
            int y1 = sunCenterY + (sunR * 7 / 8);
            int y2 = scHeight;
            int groundHeight = y2 - y1;

            g.setColor(255, 170, 0);
            int sunX = halfScWidth - sunR;
            int sunY = sunCenterY - sunR;
            int sunD = sunR * 2;
            g.fillArc(sunX, sunY, sunD, sunD, 0, 360);

            g.setColor(currColBg);
            int sunStripes = 6;
            for (int i = 0; i < sunStripes; i++) {
                int y = i * sunR / sunStripes + sunCenterY - sunR / 12;
                int stripeH = bgLineThickness * 2 * (i + 1) / sunStripes;
                g.fillRect(sunX, y, sunD, Math.max(1, stripeH));
            }
            g.fillRect(0, y1, scWidth, groundHeight);

            int spreadFactor = Math.max(4, groundHeight / Math.max(1, scWidth));
            int lineStep = Math.max(this.bgLineStep, scWidth / 8);
            int l = scWidth * spreadFactor;
            int offset = (carX - bgXOffset) / 32;
            int maxThickness = Math.max(2, bgLineThickness * 2);
            int halfNear = maxThickness / 2;
            int halfFar = 0;

            g.setColor(191, 0, 127);
            int ii = 0;
            int n = l / lineStep;
            for (int i = 0; i < n; i++) {
                int x2 = -(ii + offset % lineStep - l / 2);
                ii += lineStep;
                int x1 = x2 / spreadFactor;
                int screenX1 = x1 + halfScWidth;
                int screenX2 = x2 + halfScWidth;
                if (screenX2 + halfNear < 0 && screenX1 + halfFar < 0) continue;
                if (screenX2 - halfNear > scWidth && screenX1 - halfFar > scWidth) continue;
                g.fillTriangle(screenX1 - halfFar, y1, screenX1 + halfFar, y1, screenX2 + halfNear, y2);
                g.fillTriangle(screenX1 - halfFar, y1, screenX2 + halfNear, y2, screenX2 - halfNear, y2);
            }
            n = Math.max(8, groundHeight * 2 / lineStep);
            for (int i = 0; i < n; i++) {
                if (i == 1) continue;
                int i2 = i * i;
                int n2 = n * n;
                int y = y1 + groundHeight * i2 / n2;
                int h = 1 + (maxThickness - 1) * i2 / n2;
                g.fillRect(0, y, scWidth, h);
            }
        }
    }

    /** Crisp, resolution-independent endless-mode scenery. */
    private final int[] rocketCarScreenX = new int[6];
    private final int[] rocketCarScreenY = new int[6];
    private long endlessWorldShift = 0;

    private void drawEndlessBiomeBackground(Graphics g) {
        int phase = Math.max(0, game.getPoints()) / 50;
        int biome = (phase / 2) % 4;
        boolean night = (phase % 2) == 1;
        int skyTop, skyBottom, farColor, midColor, nearColor, accent;
        switch (biome) {
            case 1:
                skyTop = night ? 0x101D3B : 0x5CA7D4;
                skyBottom = night ? 0x263A60 : 0xDDF4F6;
                farColor = night ? 0x263B5B : 0x719DB4;
                midColor = night ? 0x344F70 : 0xA8D3DF;
                nearColor = night ? 0x263D56 : 0xD9EFF0;
                accent = night ? 0x89B8E8 : 0xFFFFFF;
                break;
            case 2:
                skyTop = night ? 0x101D32 : 0x6EB5CE;
                skyBottom = night ? 0x263B45 : 0xD9E8B8;
                farColor = night ? 0x263D3D : 0x668A72;
                midColor = night ? 0x1C453C : 0x477B55;
                nearColor = night ? 0x17372F : 0x285F3F;
                accent = night ? 0x80A6A0 : 0xA9D68B;
                break;
            case 3:
                skyTop = night ? 0x171A37 : 0x7189AC;
                skyBottom = night ? 0x3B2941 : 0xF1A06E;
                farColor = night ? 0x332B43 : 0x76545A;
                midColor = night ? 0x472C3D : 0x9A5148;
                nearColor = night ? 0x2D2638 : 0x60383B;
                accent = night ? 0xFF8750 : 0xFFB35C;
                break;
            default:
                skyTop = night ? 0x111B3A : 0x4EA5E5;
                skyBottom = night ? 0x28345C : 0xF6C27E;
                farColor = night ? 0x34365A : 0xB97966;
                midColor = night ? 0x4A405B : 0xD18B61;
                nearColor = night ? 0x3A3448 : 0xE9A45E;
                accent = night ? 0xE8B9A0 : 0xFFD18A;
                break;
        }
        currColBg = colBg = skyTop;
        currColLandscape = colLandscape = nearColor;

        // Smooth vertical sky gradient; fixed work per frame, no bitmap scaling.
        int bands = 32;
        for (int i = 0; i < bands; i++) {
            int r = ((skyTop >> 16) & 255) * (bands - i) + ((skyBottom >> 16) & 255) * i;
            int gr = ((skyTop >> 8) & 255) * (bands - i) + ((skyBottom >> 8) & 255) * i;
            int b = (skyTop & 255) * (bands - i) + (skyBottom & 255) * i;
            g.setColor(((r / bands) << 16) | ((gr / bands) << 8) | (b / bands));
            int y1 = scHeight * i / bands;
            int y2 = scHeight * (i + 1) / bands;
            g.fillRect(0, y1, scWidth, y2 - y1 + 1);
        }

        long distance = Math.max(0L, ((long) carX + endlessWorldShift) / 10L);
        if (night) {
            g.setColor(0xF0F3FF);
            for (int i = 0; i < 34; i++) {
                int sx = (int) ((i * 173L + 47L - distance / 30L) % Math.max(1, scWidth));
                int sy = 18 + (i * 47) % Math.max(30, scHeight / 2);
                g.fillRect(sx, sy, (i % 5 == 0) ? 3 : 2, (i % 5 == 0) ? 3 : 2);
            }
            int moonX = scWidth * 3 / 4 - (int) (distance / 24L % Math.max(1, scWidth / 5));
            int moonSize = Math.max(34, scHeight / 13);
            g.setColor(0xE5EEFF);
            g.fillArc(moonX, scHeight / 9, moonSize, moonSize, 0, 360);
            g.setColor(skyTop);
            g.fillArc(moonX + scHeight / 70, scHeight / 9 - scHeight / 80,
                    moonSize, moonSize, 0, 360);
        } else {
            int sunX = scWidth * 3 / 4 - (int) (distance / 35L % Math.max(1, scWidth / 5));
            int sunY = scHeight / 5;
            int sunSize = Math.max(38, scHeight / 11);
            g.setColor(accent);
            g.fillArc(sunX - sunSize / 3, sunY - sunSize / 3, sunSize * 5 / 3, sunSize * 5 / 3, 0, 360);
            g.setColor(0xFFF3D1);
            g.fillArc(sunX, sunY, sunSize, sunSize, 0, 360);
        }

        int cloudShift = (int) (distance / 8L % Math.max(1, scWidth + 180));
        g.setColor(night ? 0x4B5875 : 0xF4F7F5);
        for (int i = -1; i < 5; i++) {
            int x = i * (scWidth / 3 + 70) - cloudShift;
            int y = scHeight / 5 + (i % 3) * scHeight / 15;
            drawSceneryCloud(g, x, y, Math.max(42, scWidth / 12));
        }

        int segment = Math.max(150, scWidth / 3);
        int farShift = (int) (distance / 12L % segment);
        int midShift = (int) (distance / 5L % segment);
        for (int i = -1; i <= scWidth / segment + 2; i++) {
            int x = i * segment - farShift;
            int base = scHeight * 3 / 5;
            g.setColor(farColor);
            if (biome == 1) {
                int peak = scHeight / 5 + (i % 2) * scHeight / 12;
                g.fillTriangle(x, base, x + segment / 2, peak, x + segment, base);
                g.setColor(accent);
                g.fillTriangle(x + segment / 3, base - scHeight / 9, x + segment / 2, peak, x + segment * 2 / 3, base - scHeight / 10);
            } else if (biome == 3) {
                g.fillTriangle(x, base, x + segment / 2, scHeight / 4 + (i % 2) * scHeight / 14, x + segment, base);
            } else {
                g.fillTriangle(x, base, x + segment / 2, scHeight / 3 + (i % 3) * scHeight / 18, x + segment, base);
            }
        }

        for (int i = -1; i <= scWidth / segment + 2; i++) {
            int x = i * segment - midShift;
            int base = scHeight * 3 / 4;
            g.setColor(midColor);
            if (biome == 0) {
                g.fillRect(x + segment / 5, base - scHeight / 7, segment * 3 / 5, scHeight / 7);
                g.fillTriangle(x + segment / 5, base - scHeight / 7, x + segment / 4, base - scHeight / 4, x + segment * 4 / 5, base - scHeight / 7);
                g.setColor(accent);
                g.drawLine(x + segment / 4, base - scHeight / 7, x + segment * 3 / 4, base - scHeight / 7);
            } else if (biome == 1) {
                g.fillTriangle(x, base, x + segment / 2, base - scHeight / 5, x + segment, base);
                g.setColor(accent);
                g.drawLine(x + segment / 2, base - scHeight / 5, x + segment * 2 / 3, base - scHeight / 9);
            } else if (biome == 2) {
                g.fillTriangle(x + segment / 2, base - scHeight / 4, x + segment / 8, base, x + segment * 7 / 8, base);
                g.fillTriangle(x + segment / 2, base - scHeight / 6, x + segment / 5, base - scHeight / 12, x + segment * 4 / 5, base - scHeight / 12);
            } else {
                g.fillTriangle(x + segment / 8, base, x + segment / 2, base - scHeight / 3, x + segment * 7 / 8, base);
                g.setColor(accent);
                g.drawLine(x + segment / 2, base - scHeight / 3, x + segment * 3 / 5, base - scHeight / 5);
            }
        }

        int nearShift = (int) (distance / 2L % Math.max(1, segment / 2));
        for (int i = -1; i <= scWidth / (segment / 2) + 2; i++) {
            int x = i * (segment / 2) - nearShift;
            int base = scHeight * 4 / 5;
            if (biome == 0) {
                g.setColor(night ? 0x31594A : 0x347A4D);
                int h = scHeight / 5 + (i % 3) * scHeight / 24;
                g.fillRect(x + segment / 4, base - h, Math.max(5, segment / 35), h);
                g.fillArc(x + segment / 4 - segment / 20, base - h / 2, segment / 10, segment / 9, 0, 360);
            } else if (biome == 1) {
                g.setColor(nearColor);
                g.fillTriangle(x, base, x + segment / 5, base - scHeight / 8, x + segment * 2 / 5, base);
            } else if (biome == 2) {
                g.setColor(nearColor);
                g.fillTriangle(x + segment / 5, base - scHeight / 4, x, base, x + segment * 2 / 5, base);
            } else {
                g.setColor(nearColor);
                g.fillArc(x, base - scHeight / 9, segment / 4, scHeight / 5, 0, 360);
                g.setColor(accent);
                g.drawLine(x + segment / 8, base - scHeight / 12, x + segment / 7, base - scHeight / 24);
            }
        }
    }

    private void drawSceneryCloud(Graphics g, int x, int y, int width) {
        int h = Math.max(14, width / 3);
        g.fillArc(x, y + h / 4, width / 2, h, 0, 360);
        g.fillArc(x + width / 4, y, width / 2, h + h / 3, 0, 360);
        g.fillArc(x + width / 2, y + h / 4, width / 2, h, 0, 360);
        g.fillRect(x + width / 5, y + h / 2, width * 3 / 5, h / 2);
    }

    private void drawBodies(Graphics g) {
        Body[] bodies = getBodies();
        int bodyCount = getBodyCount();
        for (int i = 0; i < bodyCount; i++) {
            Body b = bodies[i];
            int x = b.positionFX().xAsInt();
            int y = b.positionFX().yAsInt();
            int r = FXUtil.fromFX(b.shape().getBoundingRadiusFX());

            int px = xToPX(x, y);
            int py = yToPX(x, y);
            int pr = r * 1000 / zoomOut;

            if (px + pr < 0 || px - pr > scWidth || py + pr < 0 || py - pr > scHeight) {
                continue;
            }
            if (b != leftWheel && b != rightWheel) {
                drawBody(g, b);
            }
        }
    }

    private void drawBody(Graphics g, Body b) {
        FXVector[] vertices = b.getVertices();

        int colorFill = currColBodies;
        int colorStroke = currColBodies;

        UserData userData = b.getUserData();
        if (userData instanceof MUserData) {
            MUserData mUserData = (MUserData) userData;
            colorFill = mUserData.getColor();
            colorStroke = mUserData.getColorStroke();
            if (colorFill == MUserData.COLOR_DEFAULT) {
                colorFill = currColBodies;
            }
            if (colorStroke == MUserData.COLOR_DEFAULT) {
                colorStroke = colorFill;
            }
        }

        boolean hollow = b != carbody && b != leftWheel && b != rightWheel &&
                (b.getColissionBitFlag() & (1 << CAR_COLLISION_LAYER)) != 0;

        if (vertices.length == 1) { // if shape of the body is circle
            int radius = FXUtil.fromFX(b.shape().getBoundingRadiusFX());
            g.setColor(colorStroke);
            int x = b.positionFX().xAsInt();
            int y = b.positionFX().yAsInt();
            int zoomedRadius = radius * 1000 / zoomOut;
            if (hollow) {
                g.drawArc(
                        xToPX(x, y) - zoomedRadius,
                        yToPX(x, y) - zoomedRadius,
                        radius * 2000 / zoomOut,
                        radius * 2000 / zoomOut,
                        0, 360, THICKNESS_BODIES, zoomOut, true, true, false
                );
            } else {
                drawArc(g,
                        xToPX(x, y) - zoomedRadius,
                        yToPX(x, y) - zoomedRadius,
                        radius * 2000 / zoomOut,
                        radius * 2000 / zoomOut,
                        0, 360, THICKNESS_BODIES, colorFill
                );
            }
        }
        else { // if not a circle, then a polygon
            // fill
            int p0X = vertices[0].xAsInt();
            int p0Y = vertices[0].yAsInt();
            if (!hollow) {
                g.setColor(colorFill);
                for (int i = 0; i < vertices.length - 1; i++) {
                    if (b != carbody) {
                        int piX = vertices[i].xAsInt();
                        int piY = vertices[i].yAsInt();
                        int pi1X = vertices[i + 1].xAsInt();
                        int pi1Y = vertices[i + 1].yAsInt();
                        g.fillTriangle(
                                xToPX(p0X, p0Y),
                                yToPX(p0X, p0Y),
                                xToPX(piX, piY),
                                yToPX(piX, piY),
                                xToPX(pi1X, pi1Y),
                                yToPX(pi1X, pi1Y)
                        );
                    }
                }
            }

            // stroke
            g.setColor(colorStroke);
            for (int i = 0; i < vertices.length - 1; i++) {
                int piX = vertices[i].xAsInt();
                int piY = vertices[i].yAsInt();
                int pi1X = vertices[i + 1].xAsInt();
                int pi1Y = vertices[i + 1].yAsInt();
                drawLine(g,
                        xToPX(piX, piY),
                        yToPX(piX, piY),
                        xToPX(pi1X, pi1Y),
                        yToPX(pi1X, pi1Y),
                        THICKNESS_BODIES
                );
            }
            int pnX = vertices[vertices.length - 1].xAsInt();
            int pnY = vertices[vertices.length - 1].yAsInt();
            drawLine(g,
                    xToPX(pnX, pnY),
                    yToPX(pnX, pnY),
                    xToPX(p0X, p0Y),
                    yToPX(p0X, p0Y),
                    THICKNESS_BODIES
            );
        }
    }

    private void drawCar(Graphics g) {
        if (game != null && game.isRocketCarSelected() && carbody != null) {
            drawRocketCarDetails(g);
        } else if (game != null && game.isHoverCarSelected() && carbody != null) {
            drawHoverCarDetails(g);
        }
        drawRocketBoost(g);
        drawHoverLift(g);
        if (game == null || !game.isHoverCarSelected()) {
            drawWheel(g, leftWheel);
            drawWheel(g, rightWheel);
        }
    }

    /** Magnetic hovercraft shell and glowing lift pods. */
    private void drawHoverCarDetails(Graphics g) {
        int angle = FXUtil.angleInDegrees2FX(carbody.rotation2FX());
        int cos = Mathh.cos(angle);
        int sin = Mathh.sin(angle);
        int cx = xToPX(carX, carY);
        int cy = yToPX(carX, carY);
        int noseX = xToPX(carX + 130 * cos / 1000, carY + 130 * sin / 1000);
        int noseY = yToPX(carX + 130 * cos / 1000, carY + 130 * sin / 1000);
        int tailX = xToPX(carX - 120 * cos / 1000, carY - 120 * sin / 1000);
        int tailY = yToPX(carX - 120 * cos / 1000, carY - 120 * sin / 1000);
        int sideX = -sin * 24 / 1000;
        int sideY = cos * 24 / 1000;
        g.setColor(0x285D78);
        g.fillTriangle(tailX + sideX, tailY + sideY, noseX, noseY, tailX - sideX, tailY - sideY);
        g.setColor(0x42C7D9);
        g.fillTriangle(cx - sideX, cy - sideY, noseX, noseY, cx + sideX, cy + sideY);
        g.setColor(0xDDFBFF);
        g.fillArc(cx - 24, cy - 18, 48, 28, 0, 360);
        int glow = 18 + (int)(System.currentTimeMillis() / 70 % 8);
        g.setColor(0x39D9F2);
        g.fillArc(tailX - glow, tailY - glow / 2, glow * 2, glow, 0, 360);
        int leftPadX = xToPX(carX - 70 * cos / 1000 - 38 * sin / 1000, carY - 70 * sin / 1000 + 38 * cos / 1000);
        int leftPadY = yToPX(carX - 70 * cos / 1000 - 38 * sin / 1000, carY - 70 * sin / 1000 + 38 * cos / 1000);
        int rightPadX = xToPX(carX + 70 * cos / 1000 - 38 * sin / 1000, carY + 70 * sin / 1000 + 38 * cos / 1000);
        int rightPadY = yToPX(carX + 70 * cos / 1000 - 38 * sin / 1000, carY + 70 * sin / 1000 + 38 * cos / 1000);
        g.setColor(0x7AF3FF);
        g.fillArc(leftPadX - 13, leftPadY - 8, 26, 16, 0, 360);
        g.fillArc(rightPadX - 13, rightPadY - 8, 26, 16, 0, 360);
    }

    /** Visible lift jets while the hovercraft's separate LIFT control is held. */
    private void drawHoverLift(Graphics g) {
        if (game == null || !game.isHoverCarSelected() || !game.isHoverLiftTurnedOn() || carbody == null) {
            return;
        }
        int angle = FXUtil.angleInDegrees2FX(carbody.rotation2FX());
        int cos = Mathh.cos(angle);
        int sin = Mathh.sin(angle);
        int flicker = 28 + (int) (System.currentTimeMillis() / 45 % 18);
        for (int side = -1; side <= 1; side += 2) {
            int wx = carX - 70 * cos / 1000 - side * 38 * sin / 1000;
            int wy = carY - 70 * sin / 1000 + side * 38 * cos / 1000;
            int sx = xToPX(wx, wy);
            int sy = yToPX(wx, wy);
            g.setColor(0x36BFD8);
            g.fillTriangle(sx - 8, sy + 2, sx + 8, sy + 2, sx, sy + flicker);
            g.setColor(0xD9FFFF);
            g.fillTriangle(sx - 3, sy + 2, sx + 3, sy + 2, sx, sy + flicker * 2 / 3);
        }
    }

    /**
     * Animated rocket exhaust while the player holds the accelerator.
     * The flame is drawn in screen space behind the car and follows its angle.
     */
    private void drawRocketBoost(Graphics g) {
        if (game == null || !game.isRocketCarSelected() || !game.isRocketBoostTurnedOn() || carbody == null) {
            return;
        }

        int angle = FXUtil.angleInDegrees2FX(carbody.rotation2FX());
        int cos = Mathh.cos(angle);
        int sin = Mathh.sin(angle);

        int tailX = carX - 145 * cos / 1000;
        int tailY = carY - 145 * sin / 1000;
        int tipX = carX - 390 * cos / 1000;
        int tipY = carY - 390 * sin / 1000;

        int flicker = (int) (System.currentTimeMillis() / 55 % 17);
        int spread = 28 + flicker;
        int sideX = -sin * spread / 1000;
        int sideY = cos * spread / 1000;

        int tx = xToPX(tailX, tailY);
        int ty = yToPX(tailX, tailY);
        int px = xToPX(tipX, tipY);
        int py = yToPX(tipX, tipY);

        // Long orange plume, bright yellow core and a hot white nozzle.
        g.setColor(0xF05A24);
        g.fillTriangle(tx + sideX, ty + sideY, tx - sideX, ty - sideY, px, py);
        g.setColor(0xFFB52E);
        g.fillTriangle(tx + sideX / 2, ty + sideY / 2,
                tx - sideX / 2, ty - sideY / 2,
                xToPX(carX - 285 * cos / 1000, carY - 285 * sin / 1000),
                yToPX(carX - 285 * cos / 1000, carY - 285 * sin / 1000));
        g.setColor(0xFFF4C7);
        int nozzleX = xToPX(carX - 135 * cos / 1000, carY - 135 * sin / 1000);
        int nozzleY = yToPX(carX - 135 * cos / 1000, carY - 135 * sin / 1000);
        g.fillArc(nozzleX - 5, nozzleY - 5, 10, 10, 0, 360);
        long now = System.currentTimeMillis();
        for (int i = 0; i < 12; i++) {
            int phase = (int) ((now / 38 + i * 7) % 24);
            int distance = 165 + i * 22 + phase * 2;
            int side = ((i % 3) - 1) * (10 + phase);
            int worldX = carX - distance * cos / 1000 - side * sin / 1000;
            int worldY = carY - distance * sin / 1000 + side * cos / 1000;
            int sx = xToPX(worldX, worldY);
            int sy = yToPX(worldX, worldY);
            int cube = 2 + (i % 3);
            g.setColor(i % 3 == 0 ? 0xFFF36A : (i % 3 == 1 ? 0xFF8A24 : 0xE84B1A));
            g.fillRect(sx - cube / 2, sy - cube / 2, cube, cube);
        }
    }

    private void drawRocketCarDetails(Graphics g) {
        int angle = FXUtil.angleInDegrees2FX(carbody.rotation2FX());
        int cos = Mathh.cos(angle);
        int sin = Mathh.sin(angle);

        // A pointed orange rocket-racer shell, drawn over the standard chassis.
        int[] localX = {-112, -78, 72, 128, 72, -78};
        int[] localY = {0, -25, -20, 0, 20, 25};
        int[] px = rocketCarScreenX;
        int[] py = rocketCarScreenY;
        for (int i = 0; i < localX.length; i++) {
            int wx = carX + (localX[i] * cos - localY[i] * sin) / 1000;
            int wy = carY + (localX[i] * sin + localY[i] * cos) / 1000;
            px[i] = xToPX(wx, wy);
            py[i] = yToPX(wx, wy);
        }
        g.setColor(0xD9471F);
        g.fillTriangle(px[0], py[0], px[1], py[1], px[3], py[3]);
        g.fillTriangle(px[0], py[0], px[3], py[3], px[5], py[5]);
        g.setColor(0xFF8A24);
        g.fillTriangle(px[1], py[1], px[2], py[2], px[3], py[3]);
        g.fillTriangle(px[5], py[5], px[3], py[3], px[4], py[4]);

        // Dark canopy and a bright nose stripe make the selected car distinct.
        int canopyX1 = xToPX(carX + (5 * cos + 13 * sin) / 1000,
                carY + (5 * sin - 13 * cos) / 1000);
        int canopyY1 = yToPX(carX + (5 * cos + 13 * sin) / 1000,
                carY + (5 * sin - 13 * cos) / 1000);
        int canopyX2 = xToPX(carX + (58 * cos + 11 * sin) / 1000,
                carY + (58 * sin - 11 * cos) / 1000);
        int canopyY2 = yToPX(carX + (58 * cos + 11 * sin) / 1000,
                carY + (58 * sin - 11 * cos) / 1000);
        int canopyX3 = xToPX(carX + (76 * cos - 5 * sin) / 1000,
                carY + (76 * sin + 5 * cos) / 1000);
        int canopyY3 = yToPX(carX + (76 * cos - 5 * sin) / 1000,
                carY + (76 * sin + 5 * cos) / 1000);
        g.setColor(0x183C59);
        g.fillTriangle(canopyX1, canopyY1, canopyX2, canopyY2, canopyX3, canopyY3);
        g.setColor(0x9CEBFF);
        g.drawLine(canopyX1, canopyY1, canopyX2, canopyY2);

        // Twin metal booster housings mounted behind the rear axle.
        for (int side = -1; side <= 1; side += 2) {
            int worldX = carX - 125 * cos / 1000 + side * 22 * sin / 1000;
            int worldY = carY - 125 * sin / 1000 - side * 22 * cos / 1000;
            int sx = xToPX(worldX, worldY);
            int sy = yToPX(worldX, worldY);
            g.setColor(0x303B4B);
            g.fillRect(sx - 9, sy - 7, 18, 14);
            g.setColor(0xAFC1D8);
            g.drawRect(sx - 9, sy - 7, 18, 14);
            g.setColor(0xF05A24);
            g.fillRect(sx - 4, sy - 3, 8, 6);
        }
    }

    private void drawLandscape(Graphics g) {
        Landscape landscape = getLandscape();

        if (!DebugMenu.isDebugEnabled) {
            g.setColor(currColLandscape);
        } else {
            g.setColor(255, 255, 255);
        }

        int lastX = Integer.MIN_VALUE;
        int lastY = Integer.MIN_VALUE;
        int pointsCount = 0;

        for (int i = 0; i < landscape.segmentCount(); i++) {
            int x1 = landscape.startPoint(i).xAsInt();
            int y1 = landscape.startPoint(i).yAsInt();
            int x2 = landscape.endPoint(i).xAsInt();
            int y2 = landscape.endPoint(i).yAsInt();

            if (x1 == barrierX && x2 == barrierX) {
                continue;
            }

            int x1Px = xToPX(x1, y1);
            int y1Px = yToPX(x1, y1);
            int x2Px = xToPX(x2, y2);
            int y2Px = yToPX(x2, y2);

            int minX = Math.min(x1Px, x2Px);
            int maxX = Math.max(x1Px, x2Px);
            int minY = Math.min(y1Px, y2Px);
            int maxY = Math.max(y1Px, y2Px);

            if (maxX < 0 || minX > scWidth || maxY < 0 || minY > scHeight) {
                if (pointsCount >= 2) {
                    flushLandscapePolyline(g, pointsCount);
                }
                pointsCount = 0;
                lastX = Integer.MIN_VALUE;
                lastY = Integer.MIN_VALUE;
                continue;
            }

            if (pointsCount > 0 && x1 == lastX && y1 == lastY) {
                ensurePolylineBufferSize(pointsCount + 1);
                polylineXBuf[pointsCount] = x2Px;
                polylineYBuf[pointsCount] = y2Px;
                pointsCount++;
                lastX = x2;
                lastY = y2;
            } else if (pointsCount > 0 && x2 == lastX && y2 == lastY) {
                ensurePolylineBufferSize(pointsCount + 1);
                polylineXBuf[pointsCount] = x1Px;
                polylineYBuf[pointsCount] = y1Px;
                pointsCount++;
                lastX = x1;
                lastY = y1;
            } else {
                if (pointsCount >= 2) {
                    flushLandscapePolyline(g, pointsCount);
                }
                ensurePolylineBufferSize(2);
                polylineXBuf[0] = x1Px;
                polylineYBuf[0] = y1Px;
                polylineXBuf[1] = x2Px;
                polylineYBuf[1] = y2Px;
                pointsCount = 2;
                lastX = x2;
                lastY = y2;
            }
        }

        if (pointsCount >= 2) {
            flushLandscapePolyline(g, pointsCount);
        }
    }

    private void flushLandscapePolyline(Graphics g, int pointsCount) {
        if (!DebugMenu.whatTheGame) {
            g.drawPolyline(polylineXBuf, polylineYBuf, pointsCount, THICKNESS_LANDSCAPE, zoomOut, betterGraphics, true, true);
        } else {
            for (int i = 0; i < pointsCount - 1; i++) {
                drawGroundLine(g, polylineXBuf[i], polylineYBuf[i], polylineXBuf[i + 1], polylineYBuf[i + 1], THICKNESS_LANDSCAPE);
            }
        }

        if (DebugMenu.showLinePoints) {
            g.setColor(0xff0000);
            for (int i = 0; i < pointsCount; i++) {
                g.fillArc(polylineXBuf[i] - 1, polylineYBuf[i] - 1, 2, 2, 0, 360);
            }
            g.setColor(DebugMenu.isDebugEnabled ? 0xffffff : currColLandscape);
        }
    }

    private void drawLandscape(Graphics g, int[][] structuresData, int structureRingBufferOffset, int structureCount) {
        int prevStructureEndX = 0;
        int prevStructureEndY = 0;
        for (int i = structureRingBufferOffset; i < structureRingBufferOffset + structureCount; i++) {
            int[] structureData = structuresData[i % structuresData.length];
            int c = 0;
            int endX = structureData[c++];
            int endY = structureData[c++];
            int lineCount = structureData[c++];
            int structureID = structureData[c++];
            int color = currColLandscape;
            if (DebugMenu.structureDebug) {
                Random random = new Random(structureID);
                g.setColor(64 + random.nextInt(192), 64 + random.nextInt(192), 64 + random.nextInt(192));
                color = g.getColor();
            } else {
                if (DebugMenu.isDebugEnabled) {
                    g.setColor(0xffffff);
                } else {
                    g.setColor(currColLandscape);
                }
            }

            if (xToPX(endX, endY) < 0) {
                prevStructureEndX = endX;
                prevStructureEndY = endY;
                continue;
            }

            while (c < structureData.length - 1) {
                int id = structureData[c++];
                switch (id) {
                    case ElementPlacer.DRAWING_DATA_ID_LINE:
                        int x1 = structureData[c++];
                        int y1 = structureData[c++];
                        int x2 = structureData[c++];
                        int y2 = structureData[c++];
                        drawLine(g, xToPX(x1, y1), yToPX(x1, y1), xToPX(x2, y2), yToPX(x2, y2), THICKNESS_LANDSCAPE);
                        break;
                    case ElementPlacer.DRAWING_DATA_ID_PATH: {
                        int pointsCount = structureData[c++];
                        ensurePolylineBufferSize(pointsCount);
                        for (int j = 0; j < pointsCount; j++) {
                            int x = structureData[c++];
                            int y = structureData[c++];
                            polylineXBuf[j] = xToPX(x, y);
                            polylineYBuf[j] = yToPX(x, y);
                        }
                        g.drawPolyline(polylineXBuf, polylineYBuf, pointsCount, THICKNESS_LANDSCAPE, zoomOut, betterGraphics, true, true);
                        break;
                    }
                    case ElementPlacer.DRAWING_DATA_ID_CIRCLE: {
                        int x = structureData[c++];
                        int y = structureData[c++];
                        int r = structureData[c++];
                        g.drawArc(xToPX(x - r, y - r), yToPX(x - r, y - r), r * 2 * 1000 / zoomOut, r * 2 * 1000 / zoomOut, 0, 360, THICKNESS_LANDSCAPE, zoomOut, betterGraphics, true, true);
                        break;
                    }
                    case ElementPlacer.DRAWING_DATA_ID_ARC: {
                        int x = structureData[c++];
                        int y = structureData[c++];
                        int r = structureData[c++];
                        int startAngle = structureData[c++];
                        int arcAngle = structureData[c++];
                        if (arcAngle == 0) {
                            arcAngle = 360;
                        }
                        int kx = structureData[c++];
                        int ky = structureData[c++];
                        if (DebugMenu.structureDebug) {
                            if (!DebugMenu.simulationMode) {
                                g.drawString("startAngle=" + startAngle, xToPX(x, y), yToPX(x, y), Graphics.BOTTOM | Graphics.HCENTER);
                                g.drawString("arcAngle=" + arcAngle, xToPX(x, y), yToPX(x, y), Graphics.TOP | Graphics.HCENTER);
                            }
                        }
                        int cX = x - r * kx / 100;
                        int cY = y - r * ky / 100;
                        g.drawArc(xToPX(cX, cY), yToPX(cX, cY), r*2 * kx * 10 / zoomOut, r*2 * ky * 10 / zoomOut, startAngle, arcAngle, THICKNESS_LANDSCAPE, zoomOut, betterGraphics, true, true);
                        break;
                    }
                }
            }

            if (DebugMenu.structureDebug) {
                if (prevStructureEndX == 0) {
                    prevStructureEndX = endX - 1000;
                    prevStructureEndY = endY - 100;
                }
                g.setColor(0x000033);
                String str = String.valueOf(lineCount);
                int textX = (endX + prevStructureEndX) / 2;
                int textY = (endY + prevStructureEndY) / 2;
                int x = xToPX(textX, textY);
                int y = yToPX(textX, textY);
                int w = g.stringWidth(str);
                int h = g.getFontHeight();
                g.fillRect(x - w/2, y - h/2, w, h);
                g.setColor(color);
                g.drawLine(xToPX(endX, endY), 0, xToPX(endX, endY), scHeight);
                g.drawString(str, x, y, Graphics.VCENTER | Graphics.HCENTER);
            }

            prevStructureEndX = endX;
            prevStructureEndY = endY;

            if (xToPX(endX, endY) >= scWidth) {
                break;
            }
        }
    }

//    private void drawConstraints(Graphics g) {
//        int constraintCount = getConstraintCount();
//        Constraint[] constraints = getConstraints();
//        for (int i = 0; i < constraintCount; i++) {
//            if (constraints[i] instanceof Spring) {
//                Spring spring = (Spring) constraints[i];
//                g.drawLine(xToPX(spring.getPoint1().xAsInt()),
//                        yToPX(spring.getPoint1().yAsInt()),
//                        xToPX(spring.getPoint2().xAsInt()),
//                        yToPX(spring.getPoint2().yAsInt()));
//            }
//        }
//    }

    private void drawWheel(Graphics g, Body b) {
        int radius = FXUtil.fromFX(b.shape().getBoundingRadiusFX());
        if (game.currentEffects[GameplayCanvas.EFFECT_SPEED] == null) {
            currColWheel = currColBg;
            if (MobappGameSettings.RGBMode) {
                currColWheel = GraphicsUtils.HSVToRGB(System.currentTimeMillis() * 360 / 1100 % 360, 1, 1);
            }
        }

        g.setColor(currColBodies);
        int x = b.positionFX().xAsInt();
        int y = b.positionFX().yAsInt();
        int zoomedRadius = radius * 1000 / zoomOut;
        drawArc(g,
                xToPX(x, y) - zoomedRadius,
                yToPX(x, y) - zoomedRadius,
                radius * 2000 / zoomOut,
                radius * 2000 / zoomOut,
                0, 360, THICKNESS_BODIES, currColWheel
        );
    }

    private void drawLine(Graphics g, int x1, int y1, int x2, int y2, int thickness) {
        drawLine(g, x1, y1, x2, y2, thickness, true);
    }

    private void drawLine(Graphics g, int x1, int y1, int x2, int y2, int thickness, boolean zoomThickness) {
        g.drawLine(x1, y1, x2, y2, thickness, zoomOut, betterGraphics, zoomThickness);
    }

    private void drawGroundLine(Graphics g, int x1, int y1, int x2, int y2, int thickness) {
        if (!MobappGameSettings.RGBMode) {
            g.setColor(0x333300);
        }
        int y3 = Math.max(y1, y2);
        int x3 = x1;
        if (y3 == y1) {
            x3 = x2;
        }
        g.fillTriangle(x1, y1, x2, y2, x3, y3);
        g.fillRect(x1, y3, x2 - x1, scHeight - y3);

        g.setColor(0x00ff00);

        g.drawLine(x1, y1, x2, y2, thickness, zoomOut, betterGraphics);
    }

    private void drawArc(Graphics g, int x, int y, int w, int h, int startAngle, int arcAngle, int thickness, int fillColor) {
        int prevColor = g.getColor();
        int t = thickness * 1000 / zoomOut;

        if (betterGraphics) {
            g.setColor(fillColor);
            g.fillArc(x - t / 2, y - t / 2, w + t, h + t, startAngle, arcAngle);
            g.setColor(prevColor);
            g.drawArc(x, y, w, h, startAngle, arcAngle, thickness, zoomOut, true, true, false);
        } else {
            g.setColor(fillColor);
            g.fillArc(x, y, w + 1, h + 1, startAngle, arcAngle);

            g.setColor(prevColor);
            g.drawArc(x, y, w, h, startAngle, arcAngle);
        }
    }

    public int xToPX(int x, int y) {
        if (cameraRotationMode == MobappGameSettings.CAMERA_ROTATION_STATIC) {
            return x * 1000 / zoomOut + offsetX + camOffsetX;
        } else {
            long dx = x - carX;
            long dy = y - carY;

            long rotatedX = (dx * camCos - dy * camSin) / 1000;

            return (int)(rotatedX * 1000 / zoomOut) + offsetX + camOffsetX;
        }
    }

    public int yToPX(int x, int y) {
        if (cameraRotationMode == MobappGameSettings.CAMERA_ROTATION_STATIC) {
            return y * 1000 / zoomOut + offsetY + camOffsetY;
        } else {
            long dx = x - carX;
            long dy = y - carY;

            long rotatedY = (dx * camSin + dy * camCos) / 1000;

            return (int)(rotatedY * 1000 / zoomOut) + offsetY + camOffsetY;
        }
    }

    private void ensurePolylineBufferSize(int needed) {
        if (polylineXBuf.length < needed) {
            int newSize = Math.max(polylineXBuf.length * 2, needed + 64);
            polylineXBuf = new int[newSize];
            polylineYBuf = new int[newSize];
        }
    }

    public void refreshCarPos() {
        if (carbody != null) {
            FXVector posFX = carbody.positionFX();
            carX = posFX.xAsInt();
            carY = posFX.yAsInt();
        } else {
            carX = -8000;
            carY = 0;
        }
    }

    public void refreshScreenParameters(int w, int h) {
        Logger.log("world:refreshing screen params:");
        Logger.log(w + " " + h);
        if (w <= 0 || h <= 0) {
            return;
        }

        scWidth = w;
        halfScWidth = scWidth / 2;
        scHeight = h;
        scMinSide = Math.min(scWidth, scHeight);
        bgLineStep = scMinSide / 3;
        zoomOutBase = 2000000 / scMinSide;
        calcZoomOut();
        bgLineThickness = Math.max(w, h)/250;

        try {
            betterGraphics = MobappGameSettings.isBetterGraphicsEnabled(Math.max(scWidth, scHeight) >= BIG_SCREEN_SIDE);
        } catch (Throwable ex) {
            Logger.log(ex);
        }
    }

    private void calcZoomOut() {
        if (DebugMenu.simulationMode) {
            zoomOut = 50000;
        } else {
            zoomOut = (1000 * (carY - 1000) / scMinSide);
            int zoomOutBase = this.zoomOutBase;
            if (game.currentEffects[GameplayCanvas.EFFECT_SPEED] != null) {
                if (game.currentEffects[GameplayCanvas.EFFECT_SPEED][0] > 0) {
                    zoomOut = zoomOut * game.currentEffects[GameplayCanvas.EFFECT_SPEED][2] / 100;
                    zoomOutBase = zoomOutBase * game.currentEffects[GameplayCanvas.EFFECT_SPEED][2] / 100;
                }
            }
            if (zoomOut <= 0) {
                zoomOut = -zoomOut;
                zoomOut += 1;
            }
            zoomOut += zoomOutBase;
            if (Math.abs(zoomOut) < 500000 / scMinSide) {
                zoomOut = 500000 / scMinSide * Mathh.sign(zoomOut);
            }
        }

        // for timely track generation and deleting waste objects
        viewField = scWidth * zoomOut / 1000;
        if (DebugMenu.isDebugEnabled && DebugMenu.closerWorldgen || DebugMenu.simulationMode) {
            viewField /= 4;
        }
    }

    private void calcOffset() {
        if (cameraRotationMode == MobappGameSettings.CAMERA_ROTATION_STATIC || carbody == null) {
            camCos = 1000;
            camSin = 0;
            smoothedCamRotation = 0;

            offsetX = -carX * 1000 / zoomOut + scWidth / 3;
            offsetY = -carY * 1000 / zoomOut + scHeight * 2 / 3;
            offsetY += carY * scMinSide / 20000;
            offsetY = Mathh.constrain(-carY * 1000 / zoomOut + scHeight / 16, offsetY, -carY * 1000 / zoomOut + scHeight * 4 / 5);
        } else {
            double carRotation = -carbody.rotation2FX() * 1d / FXUtil.ONE_2FX;

            if (cameraRotationMode == MobappGameSettings.CAMERA_ROTATION_DONT_FLIP) {
                double camRotation = Math.PI / 4 * Math.sin(carRotation);
                if (Math.PI / 2 < camRotation && camRotation < Math.PI * 3 / 2) {
                    camRotation = camRotation * camRotation / Math.PI * 4;
                }

                double diff = (camRotation - smoothedCamRotation) % (2 * Math.PI);
                if (diff > Math.PI) diff -= 2 * Math.PI;
                if (diff < -Math.PI) diff += 2 * Math.PI;

                smoothedCamRotation += diff * 0.15 / Math.max(FXUtil.ONE_2FX / 2, Math.abs(carbody.rotationVelocity2FX())) * FXUtil.ONE_2FX;

                camCos = (int) (Math.cos(smoothedCamRotation) * 1000);
                camSin = (int) (Math.sin(smoothedCamRotation) * 1000);
            } else {
                camCos = (int) (Math.cos(carRotation) * 1000);
                camSin = (int) (Math.sin(carRotation) * 1000);
            }

            offsetX = scWidth / 2;

            offsetY = scHeight * 2 / 3;
        }
    }

    public void moveBg(int dx) {
        bgXOffset = bgXOffset + dx;
        endlessWorldShift -= dx;
    }
}
