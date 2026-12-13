/** Conservative stopping distance in blocks, with a larger allowance for jumps and ice. */
final class TerrainGuard {
    static double margin(double horizontalSpeed){
        return Math.max(3.6,Math.min(6.0,2.0+horizontalSpeed*10));
    }
    static boolean near(double x,double z,int bx,int bz,double radius){
        double dx=Math.max(0,Math.abs(x-(bx+0.5))-0.5);
        double dz=Math.max(0,Math.abs(z-(bz+0.5))-0.5);
        return dx*dx+dz*dz<=radius*radius;
    }
    static boolean tooDeep(boolean onGround,boolean floorOne,boolean floorTwo,boolean floorThree){
        return onGround&&!floorOne&&!floorTwo&&!floorThree;
    }
}
