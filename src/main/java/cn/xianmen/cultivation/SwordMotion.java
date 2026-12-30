package cn.xianmen.cultivation;

import static java.lang.Math.*;

/** Coordinates in the launch basis, shared by runtime and the headless checks. */
public record SwordMotion(double blend,double lateral,double vertical,double depth,
                   double yawSlope,double pitchSlope,double roll) {
    public static final int CHARGE=8, RELEASE=CHARGE+6, ARRIVE=RELEASE+3, FIRST=ARRIVE+3, GAP=5;
    public static final int LAST=FIRST+2*GAP, END=LAST+6;
    static final double HALF=.84;
    public static float damage(float power,int age){
        return age==LAST?power-2*(power/3):power/3;
    }
    public static boolean hit(int age){return age>=FIRST&&age<=LAST&&(age-FIRST)%GAP==0;}
    public static float impactIndex(int age,boolean landed){
        return landed&&hit(age)?(age-FIRST)/(float)(LAST-FIRST):-1f;
    }
    static double ease(double x){
        x=clamp(x,0,1);
        return x*x*(3-2*x);
    }

    public static SwordMotion at(double age){
        double blend=ease((age-RELEASE)/(ARRIVE-RELEASE));
        double phase=(age-FIRST)*PI/GAP;
        double cut=blend*(1-ease((age-FIRST-GAP)/2.5));
        double swing=cut*sin(phase);
        double tilt=.76*cos(phase);
        double thrust=ease((age-LAST+2.5)/2.5);
        double recover=ease((age-LAST)/4);
        return new SwordMotion(blend,
                1.12*swing,1.16*swing*sin(tilt),
                -.92*swing*swing-1.4*(blend-cut)+1.4*thrust-.83*recover,
                cut*(1.18*cos(phase)-.48*sin(phase)),
                -.94*cut*cos(phase)*cos(phase),cut*tilt+thrust*.52);
    }
}
