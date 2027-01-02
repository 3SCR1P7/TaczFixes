package com.ssscript.taczfixes.client.render;

import org.joml.Vector3f;

import static java.lang.Math.*;

/** Local-space models built once on upload. Negative UV0.x selects the surface in kill_effect.fsh. */
final class KillEffectGeometry {
    private static final int STEEL = 1, GOLD = 2, BLACK = 3, BLUE = 4, LIGHT = 5, BONE = 6,
            SCULK = 7, PETAL = 8, FILAMENT = 9, POLLEN = 10;
    private static final double TURN = 2 * PI;

    interface Vertex {
        void put(float x, float y, float z, float layer, float detail);
    }

    private final Vertex vertex;

    KillEffectGeometry(Vertex vertex) {
        this.vertex = vertex;
    }

    void atmosphere(int particles) {
        for (int i = 0; i < particles + 2; i++) {
            vertex.put(-1, -1, 0, i, 0);
            vertex.put(1, -1, 0, i, 0);
            vertex.put(1, 1, 0, i, 0);
            vertex.put(-1, 1, 0, i, 0);
        }
    }

    private static Vector3f point(double x, double y, double z) {
        return new Vector3f((float) x, (float) y, (float) z);
    }

    private void emit(int surface, Vector3f p, double detail) {
        vertex.put(p.x, p.y, p.z, -surface, (float) detail);
    }

    // Eight folding vanes surround the star. The raised spine and bevels catch
    // different reflections as each vane rolls. Each outer shard moves independently.
    void obsidianStars() {
        Vector3f root = point(0, 0, 0);
        Vector3f tip = point(0, 1, 0);
        for (int blade = 1; blade <= 8; blade++) {
            for (int face : new int[]{-1, 1}) {
                Vector3f spine = point(0, .30, .14 * face);
                for (int side : new int[]{-1, 1}) {
                    Vector3f shoulder = point(.205 * side, .205, 0);
                    Vector3f barb = point(.146 * side, .57, 0);
                    Vector3f heel = point(.151 * side, .22, .052 * face);
                    Vector3f edge = point(.109 * side, .56, .039 * face);
                    quad(blade, root, shoulder, heel, spine);
                    quad(blade, shoulder, barb, edge, heel);
                    quad(blade, heel, edge, tip, spine);
                    quad(blade, barb, tip, tip, edge);
                }
            }
        }
        for (int shard = 9; shard <= 32; shard++) {
            Vector3f a = point(-.36, .05, -.17);
            Vector3f b = point(.27, -.19, -.26);
            Vector3f c = point(.11, -.22, .32);
            quad(shard, a, b, c, a);
            quad(shard, a, tip, b, a);
            quad(shard, b, tip, c, b);
            quad(shard, c, tip, a, c);
        }
    }

    // Three closed pieces share the same oblique cuts until the shatter. UV0.x identifies
    // the moving piece, UV0.y runs across each facet and is negative on the cut faces.
    void iceAge() {
        Vector3f[][] rings = new Vector3f[4][6];
        Vector3f tip = point(.14, 1, -.10);
        for (int i = 0; i < 6; i++) {
            double x = cos(TURN * i / 6), z = sin(TURN * i / 6);
            rings[0][i] = point(.78 * x, 0, .78 * z);
            rings[1][i] = point(x, .31 + .09 * x + .035 * z, z);
            rings[2][i] = point(.83 * x, .74 - .07 * x + .065 * z, .83 * z);
            rings[3][i] = tip;
        }
        for (int crystal = 0; crystal < 12; crystal++) {
            for (int part = 0; part < 3; part++) {
                int piece = 1 + crystal * 3 + part;
                Vector3f[] base = rings[part], top = rings[part + 1];
                for (int i = 0; i < 6; i++) {
                    int next = (i + 1) % 6;
                    emit(piece, base[i], 0);
                    emit(piece, base[next], 1);
                    emit(piece, top[next], 1);
                    emit(piece, top[i], 0);
                }
                iceCap(piece, base);
                if (part < 2) iceCap(piece, top);
            }
        }
    }

    private void iceCap(int piece, Vector3f[] ring) {
        for (int i = 1; i <= 3; i += 2) {
            emit(piece, ring[0], -1);
            emit(piece, ring[i], -1);
            emit(piece, ring[i + 1], -1);
            emit(piece, ring[i + 2], -1);
        }
    }

    private void quad(int surface, Vector3f a, Vector3f b, Vector3f c, Vector3f d) {
        emit(surface, a, 0);
        emit(surface, b, 0);
        emit(surface, c, 0);
        emit(surface, d, 0);
    }

    // A turned part. Pairs describe height and radius, including the interior of hollow parts.
    private void lathe(int surface, int sides, double... profile) {
        for (int i = 0; i < sides; i++) {
            double a = TURN * (i - .5) / sides, b = TURN * (i + .5) / sides;
            Vector3f left = null, right = null;
            for (int j = 0; j < profile.length; j += 2) {
                double y = profile[j], r = profile[j + 1];
                Vector3f nextLeft = point(sin(a) * r, y, cos(a) * r);
                Vector3f nextRight = point(sin(b) * r, y, cos(b) * r);
                if (left != null) quad(surface, left, right, nextRight, nextLeft);
                left = nextLeft;
                right = nextRight;
            }
        }
    }

    // Chamfered rail with independently tapered ends. The long axis lies in the local XY plane.
    private void rail(int surface, double x, double y, double endX, double endY,
                      double startWidth, double endWidth, double z, double depth) {
        double length = hypot(endX - x, endY - y);
        double nx = (endY - y) / length, ny = (x - endX) / length;
        Vector3f a = point(x, y, z), b = point(endX, endY, z);
        Vector3f prevA = null, prevB = null;
        for (int i = 0; i <= 8; i++) {
            double w = max(-1, min(1, 1.18 * cos(i * PI / 4)));
            double d = max(-1, min(1, 1.18 * sin(i * PI / 4))) * depth;
            Vector3f nextA = point(x + nx * startWidth * w, y + ny * startWidth * w, z + d);
            Vector3f nextB = point(endX + nx * endWidth * w, endY + ny * endWidth * w, z + d);
            if (i != 0) {
                quad(surface, prevA, prevB, nextB, nextA);
                quad(surface, a, prevA, nextA, a);
                quad(surface, b, nextB, prevB, b);
            }
            prevA = nextA;
            prevB = nextB;
        }
    }

    void champion() {
        lathe(BLACK, 8, -.68, 0, -.68, .315, -.65, .34, -.52, .32, -.485, .285, -.485, 0);
        lathe(GOLD, 8, -.66, .32, -.65, .345, -.63, .345, -.625, .32);
        lathe(GOLD, 16, -.49, .25, -.46, .25, -.45, .19, -.425, .19, -.41, .14,
                -.32, .074, -.245, .074, -.22, .135, -.204, .135, -.19, .095);
        lathe(BLACK, 16, -.34, .08, -.26, .08, -.25, .09);
        lathe(GOLD, 24, -.2, 0, -.2, .105, -.155, .20, -.087, .27, .02, .335,
                .295, .407, .357, .426, .39, .426, .39, .392, .29, .378, .012, .306, -.128, .185, -.128, 0);
        lathe(BLACK, 24, .285, .407, .309, .424, .35, .424, .355, .42);
        lathe(GOLD, 24, .34, .417, .36, .444, .385, .444, .405, .422, .405, .389, .378, .389);
        for (int i = 0; i < 24; i++) {
            double a = i * TURN / 24;
            // Fluted lower bowl and inset gold fasteners around the black lip.
            Vector3f low = point(sin(a) * .179, -.169, cos(a) * .179);
            Vector3f high = point(sin(a) * .365, .126, cos(a) * .365);
            Vector3f ridge = point(sin(a) * .36, .025, cos(a) * .36);
            for (int sign : new int[]{-1, 1}) {
                Vector3f edge = point(sin(a + sign * .084) * .338, .025, cos(a + sign * .084) * .338);
                quad(GOLD, low, ridge, high, edge);
            }
            Vector3f pin = point(sin(a) * .424, .324, cos(a) * .424);
            Vector3f tangent = point(cos(a) * .013, 0, -sin(a) * .013);
            quad(GOLD, new Vector3f(pin).add(tangent), new Vector3f(pin).add(0, .013f, 0),
                    new Vector3f(pin).sub(tangent), new Vector3f(pin).sub(0, .013f, 0));
        }
        for (int side : new int[]{-1, 1}) {
            rail(GOLD, side * .385, .26, side * .605, .31, .05, .034, 0, .052);
            rail(GOLD, side * .59, .33, side * .555, .095, .04, .033, 0, .047);
            rail(GOLD, side * .567, .11, side * .287, -.07, .036, .024, 0, .04);
            rail(BLACK, side * .586, .269, side * .562, .127, .013, .011, .048, .004);
            rail(GOLD, -.194, -.566, .194, -.566, .042, .042, side * .31, .009);
            rail(BLACK, -.178, -.566, .178, -.566, .029, .029, side * .321, .004);
            for (int i = -1; i <= 1; i++) {
                double x = .066 * i;
                rail(GOLD, x - .016, -.584, x + .009, -.548, .012, .012, side * .328, .003);
            }
            for (int i = 0; i < 5; i++) {
                double a = i * TURN / 5;
                Vector3f tip = point(sin(a) * .137, .125 + cos(a) * .137, side * .413);
                Vector3f center = point(0, .125, side * .457);
                for (int s : new int[]{-1, 1}) {
                    double b = a + s * PI / 5;
                    Vector3f notch = point(sin(b) * .066, .125 + cos(b) * .066, side * .411);
                    quad(GOLD, tip, notch, center, tip);
                    quad(BLACK, tip, notch, starMount(notch, side), starMount(tip, side));
                }
            }
        }
    }

    private static Vector3f starMount(Vector3f p, int side) {
        double radius = .324 + .26 * p.y;
        return point(p.x, p.y, side * sqrt(radius * radius - p.x * p.x));
    }

    void ocean() {
        lathe(BLUE, 10, -.885, 0, -.79, .046, -.20, .046, -.115, .079, .02, .08, .02, 0);
        for (int i = 0; i < 7; i++) {
            double y = -.755 + i * .072;
            lathe(BLACK, 10, y, .045, y + .009, .051, y + .062, .051, y + .065, .045);
        }
        lathe(GOLD, 10, -.29, .045, -.27, .058, -.242, .058, -.234, .045);
        lathe(STEEL, 10, -.20, .05, -.155, .09, -.083, .09, -.06, .067);
        for (int s : new int[]{-1, 1}) {
            rail(BLUE, 0, -.105, s * .289, .123, .084, .055, 0, .06);
            rail(GOLD, s * .054, -.154, s * .27, .018, .018, .009, 0, .05);
            rail(STEEL, s * .099, -.023, s * .297, .137, .046, .022, 0, .071);
            rail(LIGHT, s * .072, -.044, s * .275, .122, .014, .009, 0, .074);
            rail(BLUE, s * .286, .084, s * .308, .334, .056, .037, 0, .048);
            rail(LIGHT, s * .286, .103, s * .308, .34, .012, .009, 0, .05);
            rail(GOLD, s * .303, .268, s * .305, .309, .059, .062, 0, .055);
            blade(s * .31, .29, .68, .098, s * .093);
        }
        rail(BLUE, 0, -.075, 0, .381, .079, .05, 0, .091);
        rail(LIGHT, 0, -.056, 0, .394, .016, .011, 0, .093);
        rail(GOLD, 0, .312, 0, .368, .076, .09, 0, .097);
        blade(0, .336, .878, .132, 0);
        for (int s : new int[]{-1, 1}) {
            rail(GOLD, 0, -.113, 0, .004, .004, .103, s * .098, .013);
            rail(GOLD, 0, .004, 0, .125, .103, .004, s * .098, .013);
            rail(LIGHT, 0, -.071, 0, .004, .002, .059, s * .113, .012);
            rail(LIGHT, 0, .004, 0, .082, .059, .002, s * .113, .012);
        }
    }

    private void blade(double x, double y, double top, double width, double lean) {
        Vector3f tip = point(x + lean, top, 0);
        for (int face : new int[]{1, -1}) {
            Vector3f ridge = point(x + lean * .26, y + .109, face * .067);
            Vector3f base = point(x, y, face * .047);
            for (int s : new int[]{-1, 1}) {
                Vector3f shoulder = point(x + lean * .37 + width * .67 * s, y + .14, 0);
                Vector3f barb = point(x + lean * .1 + width * 1.14 * s, y + .022, 0);
                Vector3f root = point(x + width * .47 * s, y + .068, face * .028);
                Vector3f bevel = point(x + lean * .37 + width * .47 * s, y + .134, face * .034);
                quad(STEEL, tip, shoulder, bevel, tip);
                quad(STEEL, shoulder, barb, root, bevel);
                quad(BLUE, tip, bevel, ridge, tip);
                quad(STEEL, ridge, bevel, root, base);
                quad(LIGHT, tip, ridge, point(ridge.x + .014 * s, ridge.y, ridge.z), tip);
                quad(BLUE, root, barb, point(root.x, root.y, 0), root);
            }
        }
    }

    void sculk() {
        // Interlocking shell, split jaw, recessed soul chamber and a pair of segmented sensors.
        rail(SCULK, 0, -.53, 0, .055, .156, .42, -.09, .156);
        rail(BLACK, 0, -.393, 0, .16, .103, .241, .036, .09);
        rail(LIGHT, 0, -.35, 0, -.12, .014, .121, .128, .024);
        rail(LIGHT, 0, -.12, 0, .025, .121, .031, .128, .024);
        rail(SCULK, 0, .105, 0, .422, .245, .339, -.013, .226);
        rail(BLACK, 0, .405, 0, .46, .327, .271, -.013, .186);
        for (int s : new int[]{-1, 1}) {
            rail(SCULK, s * .282, .214, s * .534, .343, .126, .09, 0, .105);
            rail(SCULK, s * .511, .308, s * .567, .609, .088, .057, 0, .079);
            rail(SCULK, s * .565, .585, s * .473, .769, .062, .026, 0, .053);
            rail(LIGHT, s * .398, .302, s * .533, .383, .021, .018, .109, .01);
            for (int i = 0; i < 4; i++) {
                double x = .54 + i * .011, y = .396 + .069 * i;
                rail(i == 2 ? SCULK : LIGHT, s * (x - .068), y, s * (x + .047), y + .04, .015, .009, .08, .008);
            }
            rail(SCULK, s * .319, .311, s * .419, .537, .063, .023, -.04, .049);
            rail(LIGHT, s * .405, .5, s * .432, .589, .02, .008, -.04, .024);
            rail(BLACK, s * .012, .128, s * .286, .225, .056, .082, .211, .018);
            for (int i = 0; i < 4; i++) {
                double x = .038 + .063 * i, y = .114 + .021 * i;
                rail(BONE, s * x, y + .052, s * x, y - (i % 2 == 0 ? .032 : .009), .021, .009, .232, .018);
            }
            rail(SCULK, s * .291, -.145, s * .533, .082, .122, .151, -.038, .156);
            rail(SCULK, s * .39, -.10, s * .614, .062, .09, .069, .122, .031);
            for (int i = 0; i < 4; i++) {
                double x = .394 - i * .053, y = .047 - i * .125;
                rail(BONE, s * x, y, s * (x - .089), y - .068, .058, .046, .16, .048);
                rail(BONE, s * (x - .098), y - .064, s * (.105 - .016 * i), y - .127, .046, .013, .193, .041);
            }
        }
    }

    void inferno() {
        for (int i = 0; i < 5; i++) {
            double angle = i * TURN / 5 + .24;
            Vector3f center = point(.278 * cos(angle), .174 + .145 * sin(angle), .219 * sin(angle));
            Vector3f stem = point(-.058, -.272, 0);
            Vector3f axis = point(cos(angle), .59 + .21 * sin(angle), sin(angle)).normalize();
            Vector3f across = point(-sin(angle), 0, cos(angle));
            Vector3f up = new Vector3f(axis).cross(across);
            ribbon(stem, center, .017, FILAMENT);
            for (int j = 0; j < 6; j++) {
                double phase = j * TURN / 6 + i * .79;
                Vector3f radial = new Vector3f(across).mul((float) cos(phase)).fma((float) sin(phase), up);
                Vector3f side = new Vector3f(radial).cross(axis);
                Vector3f last = center;
                for (int k = 0; k <= 12; k++) {
                    double t = k / 12.0;
                    double reach = .31 * t + .11 * sin(t * PI);
                    double curl = .37 * t * t + .037 * sin(8 * t + phase) * t;
                    double width = .058 * pow(sin(PI * t), .66);
                    Vector3f mid = new Vector3f(center).fma((float) reach, axis).fma((float) curl, radial)
                            .fma((float) (.056 * t * sin(8 * t + phase)), side);
                    // Two folded faces produce a moving satin highlight along the petal.
                    Vector3f fold = new Vector3f(mid).fma((float) (-width * .48), radial);
                    if (k > 0) {
                        double previous = (k - 1) / 12.0;
                        double prevWidth = .058 * pow(sin(PI * previous), .66);
                        for (int s : new int[]{-1, 1}) {
                            emit(PETAL, new Vector3f(last).fma((float) (-prevWidth * .48), radial), previous);
                            emit(PETAL, new Vector3f(last).fma((float) (s * prevWidth), side), previous);
                            emit(PETAL, new Vector3f(mid).fma((float) (s * width), side), t);
                            emit(PETAL, fold, t);
                        }
                    }
                    last = mid;
                }
                last = center;
                for (int k = 1; k <= 9; k++) {
                    float t = k / 9f;
                    Vector3f tip = new Vector3f(center).fma(t * (.44f + .04f * (j % 3)), axis)
                            .fma(.258f * t * t, radial).add(0, .092f * t * t, 0);
                    ribbon(last, tip, .0045, FILAMENT);
                    last = tip;
                }
                ribbon(last, new Vector3f(last).fma(.046f, side), .012, POLLEN);
            }
        }
        rail(BLACK, .03, -.855, -.058, -.26, .034, .02, 0, .022);
        for (int i = 0; i < 9; i++) {
            double x = (i - 4) * .094;
            rail(BLACK, x, -.864, 1.47 * x, -.655 + .112 * sin(8 * i), .065, .004, .12 * cos(i), .068);
        }
    }

    private void ribbon(Vector3f a, Vector3f b, double width, int surface) {
        Vector3f right = point(width, 0, 0), up = point(0, width, 0);
        for (Vector3f axis : new Vector3f[]{right, up}) {
            quad(surface, new Vector3f(a).add(axis), new Vector3f(b).add(axis),
                    new Vector3f(b).sub(axis), new Vector3f(a).sub(axis));
        }
    }
}
