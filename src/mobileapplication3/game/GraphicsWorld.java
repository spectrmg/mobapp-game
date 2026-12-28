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
        biomeOriginX = spawnX;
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

    private long endlessWorldShift = 0;
    private int biomeOriginX;

    private static final int[][] BIOME_PALETTES = {
        {0x385BA6, 0xF3A4BD, 0x665995, 0x49477C, 0x302E57, 0xFFD482},
        {0x101333, 0x442B69, 0x38315D, 0x39315F, 0x252247, 0x57E4FF},
        {0x5CA7D4, 0xDDF4F6, 0x719DB4, 0xA8D3DF, 0xD9EFF0, 0xFFFFFF},
        {0x101D3B, 0x263A60, 0x263B5B, 0x344F70, 0x263D56, 0x89B8E8},
        {0x6EB5CE, 0xD9E8B8, 0x668A72, 0x477B55, 0x285F3F, 0xA9D68B},
        {0x101D32, 0x263B45, 0x263D3D, 0x1C453C, 0x17372F, 0x80A6A0},
        {0x7189AC, 0xF1A06E, 0x76545A, 0x9A5148, 0x60383B, 0xFFB35C},
        {0x171A37, 0x3B2941, 0x332B43, 0x472C3D, 0x2D2638, 0xFF8750}
    };

    private static int blendColor(int a, int b, int amount, int total) {
        int r = (((a >> 16) & 255) * (total - amount) + ((b >> 16) & 255) * amount) / total;
        int green = (((a >> 8) & 255) * (total - amount) + ((b >> 8) & 255) * amount) / total;
        int blue = ((a & 255) * (total - amount) + (b & 255) * amount) / total;
        return (r << 16) | (green << 8) | blue;
    }

    private static final String[] BIOME_IMAGES = {
        "/biomes/city-tile.jpg", "/biomes/snow-tile.jpg",
        "/biomes/forest-tile.jpg", "/biomes/volcano-tile.jpg"
    };
    private static final String[] BIOME_HD_IMAGES = {
        "/biomes/city-hd.jpg", "/biomes/snow-hd.jpg",
        "/biomes/forest-hd.jpg", "/biomes/volcano-hd.jpg"
    };
    private volatile Image biomeImage;
    private volatile int imageRequest;
    private int requestedBiome = -1;
    private int requestedHeight = -1;

    public long getBiomeDistance() {
        return Math.max(0L, (long) carX + endlessWorldShift - biomeOriginX);
    }

    private void requestBiomeImage(final int biome, final int height) {
        final int request = ++imageRequest;
        new Thread(new Runnable() {
            public void run() {
                try {
                    // Both sizes are prepared offline. Avoid software scaling
                    // and its large temporary pixel arrays on mobile devices.
                    Image image = Image.createImage((height > 540 ? BIOME_HD_IMAGES : BIOME_IMAGES)[biome]);
                    if (request == imageRequest && image != null) biomeImage = image;
                } catch (Exception ex) {
                    Logger.log(ex);
                } catch (OutOfMemoryError ex) {
                    Logger.log("Not enough memory for biome image");
                }
            }
        }, "biome loader").start();
    }

    private void drawEndlessBiomeBackground(Graphics g) {
        int biome = (game.getBiomePhase() / 2) % 4;
        if (requestedBiome != biome || requestedHeight != scHeight) {
            requestedBiome = biome;
            requestedHeight = scHeight;
            requestBiomeImage(biome, scHeight);
        }
        Image image = biomeImage;
        if (image == null) {
            g.setColor(BIOME_PALETTES[biome * 2][0]);
            g.fillRect(0, 0, scWidth, scHeight);
            return;
        }
        int width = image.getWidth();
        int height = image.getHeight();
        if (width <= 0 || height <= 0) return;
        int shift = positiveModulo(getBiomeDistance() / 12L, width);
        int y = (scHeight - height) / 2;
        if (y > 0) {
            g.setColor(BIOME_PALETTES[biome * 2][0]);
            g.fillRect(0, 0, scWidth, y);
            g.fillRect(0, y + height, scWidth, scHeight - y - height);
        }
        for (int x = -shift; x < scWidth; x += width) {
            g.drawImage(image, x, y, Graphics.TOP | Graphics.LEFT);
        }
    }

    private void drawProceduralBiomeBackground(Graphics g) {
        int phase = game.getBiomePhase();
        int biome = (phase / 2) % 4;
        boolean night = (phase % 2) == 1;
        int[] palette = BIOME_PALETTES[phase % BIOME_PALETTES.length];
        int[] next = BIOME_PALETTES[(phase + 1) % BIOME_PALETTES.length];
        // Blend colors near the end of each phase.
        int blend = Math.max(0, Math.max(0, game.getPoints()) % 50 - 38);
        int skyTop = blendColor(palette[0], next[0], blend, 12);
        int skyBottom = blendColor(palette[1], next[1], blend, 12);
        int farColor = blendColor(palette[2], next[2], blend, 12);
        int midColor = blendColor(palette[3], next[3], blend, 12);
        int nearColor = blendColor(palette[4], next[4], blend, 12);
        int accent = blendColor(palette[5], next[5], blend, 12);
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
                int sx = positiveModulo(i * 173L + 47L - distance / 30L, Math.max(1, scWidth));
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

        int cloudSpacing = Math.max(1, scWidth / 3 + 70);
        long cloudTravel = distance / 8L;
        int cloudShift = (int) (cloudTravel % cloudSpacing);
        long cloudIndex = cloudTravel / cloudSpacing;
        g.setColor(night ? 0x4B5875 : 0xF4F7F5);
        for (int i = -1; i <= scWidth / cloudSpacing + 2; i++) {
            int x = i * cloudSpacing - cloudShift;
            int variant = positiveModulo(cloudIndex + i, 3);
            int y = scHeight / 5 + variant * scHeight / 15;
            drawSceneryCloud(g, x, y, Math.max(42, scWidth / 12));
        }

        int segment = Math.max(150, scWidth / 3);
        long farTravel = distance / 12L;
        int farShift = (int) (farTravel % segment);
        long midTravel = distance / 5L;
        int midShift = (int) (midTravel % segment);
        for (int i = -1; i <= scWidth / segment + 2; i++) {
            int x = i * segment - farShift;
            int base = scHeight * 3 / 5;
            g.setColor(farColor);
            if (biome == 0) {
                int variant = positiveModulo(farTravel / segment + i, 4);
                int top = base - scHeight / 5 - variant * scHeight / 30;
                g.fillRect(x, top, segment * 3 / 4, base - top);
                g.fillRect(x + segment * 3 / 4, top + scHeight / 15, segment / 4, base - top);
            } else if (biome == 1) {
                int peak = scHeight / 5 + positiveModulo(farTravel / segment + i, 2) * scHeight / 12;
                g.fillTriangle(x, base, x + segment / 2, peak, x + segment, base);
                g.setColor(accent);
                g.fillTriangle(x + segment / 3, base - scHeight / 9, x + segment / 2, peak, x + segment * 2 / 3, base - scHeight / 10);
            } else if (biome == 3) {
                g.fillTriangle(x, base, x + segment / 2, scHeight / 4 + positiveModulo(farTravel / segment + i, 2) * scHeight / 14, x + segment, base);
            } else {
                g.fillTriangle(x, base, x + segment / 2, scHeight / 3 + positiveModulo(farTravel / segment + i, 3) * scHeight / 18, x + segment, base);
            }
        }

        for (int i = -1; i <= scWidth / segment + 2; i++) {
            int x = i * segment - midShift;
            int base = scHeight * 3 / 4;
            g.setColor(midColor);
            if (biome == 0) {
                drawCityBuilding(g, x + segment / 12, base, segment / 3,
                        scHeight / 5 + positiveModulo(midTravel / segment + i, 3) * scHeight / 24,
                        midColor, accent, night);
                drawCityBuilding(g, x + segment / 2, base, segment * 2 / 5,
                        scHeight / 4 + positiveModulo(midTravel / segment + i + 1, 3) * scHeight / 25,
                        midColor, accent, night);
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

        long nearTravel = distance / 2L;
        int nearSpacing = Math.max(1, segment / 2);
        int nearShift = (int) (nearTravel % nearSpacing);
        for (int i = -1; i <= scWidth / (segment / 2) + 2; i++) {
            int x = i * (segment / 2) - nearShift;
            int base = scHeight * 4 / 5;
            if (biome == 0) {
                int h = scHeight / 14 + positiveModulo(nearTravel / nearSpacing + i, 3) * scHeight / 35;
                g.setColor(nearColor);
                g.fillRect(x, base - h, nearSpacing + 1, h);
                g.setColor(accent);
                g.fillRect(x + nearSpacing / 8, base - h + 3, nearSpacing * 3 / 4, Math.max(1, scHeight / 150));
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

    private void drawCityBuilding(Graphics g, int x, int base, int width, int height,
                                  int color, int light, boolean night) {
        int top = base - height;
        g.setColor(color);
        g.fillRect(x, top, width, height);
        g.fillRect(x + width / 4, top - Math.max(2, height / 16), width / 2, Math.max(2, height / 16));
        g.setColor(night ? light : 0xE8B8CB);
        int stepX = Math.max(5, width / 4);
        int stepY = Math.max(6, height / 7);
        for (int row = 1; row < 7; row++) {
            for (int col = 1; col < 4; col++) {
                if ((row + col) % 4 != 0) {
                    g.fillRect(x + col * stepX - stepX / 2, top + row * stepY,
                            Math.max(2, stepX / 3), Math.max(2, stepY / 3));
                }
            }
        }
    }

    private static int positiveModulo(long value, int modulus) {
        int result = (int) (value % modulus);
        return result < 0 ? result + modulus : result;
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
            if (b != leftWheel && b != rightWheel && !(b == carbody && game != null &&
                    (game.isRocketCarSelected() || game.isHoverCarSelected()))) {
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
                for (int i = 1; i < vertices.length - 1; i++) {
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

    // Vehicle decorations are projected from chassis coordinates so they follow
    // camera rotation and zoom just like the physics body.
    private final int[] vehiclePX = new int[8];
    private final int[] vehiclePY = new int[8];
    private int vehicleCos;
    private int vehicleSin;
    private static final int[] ROCKET_SHELL = {-120, 0, -82, -24, 66, -20, 132, 0, 66, 20, -82, 24};
    private static final int[] HOVER_SHELL = {-128, 0, -88, -27, 55, -24, 130, 0, 55, 24, -88, 27};
    private static final int[] CANOPY = {-5, -14, 34, -18, 70, -5, 35, 4};
    private static final int[] REAR_POD = {-140, -11, -110, -11, -100, 0, -110, 11, -140, 11};
    private static final int[] HOVER_PAD = {-28, -8, 17, -8, 28, 0, 17, 8, -28, 8};

    private void projectVehiclePoint(int x, int y, int index) {
        int wx = carX + (x * vehicleCos - y * vehicleSin) / 1000;
        int wy = carY + (x * vehicleSin + y * vehicleCos) / 1000;
        vehiclePX[index] = xToPX(wx, wy);
        vehiclePY[index] = yToPX(wx, wy);
    }

    private void vehiclePolygon(Graphics g, int color, int[] points, int dx, int dy) {
        int count = points.length / 2;
        for (int i = 0; i < count; i++) {
            projectVehiclePoint(points[i * 2] + dx, points[i * 2 + 1] + dy, i);
        }
        g.setColor(color);
        for (int i = 1; i < count - 1; i++) {
            g.fillTriangle(vehiclePX[0], vehiclePY[0], vehiclePX[i], vehiclePY[i],
                    vehiclePX[i + 1], vehiclePY[i + 1]);
        }
    }

    private void vehicleTriangle(Graphics g, int color, int ax, int ay, int bx, int by, int cx, int cy) {
        projectVehiclePoint(ax, ay, 0);
        projectVehiclePoint(bx, by, 1);
        projectVehiclePoint(cx, cy, 2);
        g.setColor(color);
        g.fillTriangle(vehiclePX[0], vehiclePY[0], vehiclePX[1], vehiclePY[1], vehiclePX[2], vehiclePY[2]);
    }

    private void drawCar(Graphics g) {
        boolean rocket = game != null && game.isRocketCarSelected();
        boolean hover = game != null && game.isHoverCarSelected();
        if ((rocket || hover) && carbody != null) {
            int angle = FXUtil.angleInDegrees2FX(carbody.rotation2FX());
            vehicleCos = Mathh.cos(angle);
            vehicleSin = Mathh.sin(angle);
            if (rocket && game.isRocketBoostTurnedOn()) {
                int length = 225 + (int) (System.currentTimeMillis() / 55 % 35);
                vehicleTriangle(g, 0xEF5224, -133, -15, -133, 15, -length - 115, 0);
                vehicleTriangle(g, 0xFFC44D, -135, -9, -135, 9, -length - 65, 0);
                vehicleTriangle(g, 0xFFF5D2, -135, -4, -135, 4, -190, 0);
            }
            if (hover && game.isHoverLiftTurnedOn()) {
                int length = 35 + (int) (System.currentTimeMillis() / 45 % 16);
                for (int x = -80; x <= 80; x += 160) {
                    vehicleTriangle(g, 0x2DAFC9, x - 12, 22, x + 12, 22, x, 22 + length);
                    vehicleTriangle(g, 0xCBFAFF, x - 5, 22, x + 5, 22, x, 22 + length * 2 / 3);
                }
            }
            vehiclePolygon(g, rocket ? 0xA93819 : 0x24546C, rocket ? ROCKET_SHELL : HOVER_SHELL, 0, 0);
            vehicleTriangle(g, rocket ? 0xFF922C : 0x49C6D7, -82, -21, 65, -18, 127, 0);
            vehicleTriangle(g, rocket ? 0xE75A20 : 0x2993AD, -82, -21, 127, 0, -82, 21);
            vehiclePolygon(g, 0x173A52, CANOPY, 0, 0);
            vehicleTriangle(g, 0x8EDDEC, 1, -13, 32, -16, 48, -12);
            if (rocket) {
                vehiclePolygon(g, 0x394957, REAR_POD, 0, 0);
                vehicleTriangle(g, 0xFFCF6A, 88, -8, 105, -4, 120, 0);
            } else {
                vehiclePolygon(g, 0x183D50, HOVER_PAD, -74, 23);
                vehiclePolygon(g, 0x183D50, HOVER_PAD, 74, 23);
                vehicleTriangle(g, 0x74F2FF, -98, 24, -49, 24, -74, 29);
                vehicleTriangle(g, 0x74F2FF, 50, 24, 99, 24, 74, 29);
            }
        }
        if (!hover) {
            drawWheel(g, leftWheel);
            drawWheel(g, rightWheel);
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

    private boolean useRoadOutline() {
        return WorldGen.isEnabled && game != null && !DebugMenu.isDebugEnabled && !DebugMenu.whatTheGame;
    }

    private void drawRoadPolyline(Graphics g, int count) {
        if (useRoadOutline()) {
            g.setColor(0x11182D);
            g.drawPolyline(polylineXBuf, polylineYBuf, count, THICKNESS_LANDSCAPE + 16, zoomOut, betterGraphics, true, true);
            g.setColor(0xFFD477);
        }
        g.drawPolyline(polylineXBuf, polylineYBuf, count, THICKNESS_LANDSCAPE, zoomOut, betterGraphics, true, true);
    }

    private void drawRoadLine(Graphics g, int x1, int y1, int x2, int y2) {
        if (useRoadOutline()) {
            g.setColor(0x11182D);
            drawLine(g, x1, y1, x2, y2, THICKNESS_LANDSCAPE + 16);
            g.setColor(0xFFD477);
        }
        drawLine(g, x1, y1, x2, y2, THICKNESS_LANDSCAPE);
    }

    private void drawRoadArc(Graphics g, int x, int y, int width, int height, int start, int arc) {
        if (useRoadOutline()) {
            g.setColor(0x11182D);
            g.drawArc(x, y, width, height, start, arc, THICKNESS_LANDSCAPE + 16, zoomOut, betterGraphics, true, true);
            g.setColor(0xFFD477);
        }
        g.drawArc(x, y, width, height, start, arc, THICKNESS_LANDSCAPE, zoomOut, betterGraphics, true, true);
    }

    private void flushLandscapePolyline(Graphics g, int pointsCount) {
        if (!DebugMenu.whatTheGame) {
            drawRoadPolyline(g, pointsCount);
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
                        drawRoadLine(g, xToPX(x1, y1), yToPX(x1, y1), xToPX(x2, y2), yToPX(x2, y2));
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
                        drawRoadPolyline(g, pointsCount);
                        break;
                    }
                    case ElementPlacer.DRAWING_DATA_ID_CIRCLE: {
                        int x = structureData[c++];
                        int y = structureData[c++];
                        int r = structureData[c++];
                        drawRoadArc(g, xToPX(x - r, y - r), yToPX(x - r, y - r), r * 2 * 1000 / zoomOut, r * 2 * 1000 / zoomOut, 0, 360);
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
                        drawRoadArc(g, xToPX(cX, cY), yToPX(cX, cY), r*2 * kx * 10 / zoomOut, r*2 * ky * 10 / zoomOut, startAngle, arcAngle);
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
