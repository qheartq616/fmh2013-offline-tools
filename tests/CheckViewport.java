package com.sigames.fmh2013;

public class CheckViewport {
    public static void main(String[] args) {
        Viewport area = new Viewport();
        int checks = 0;
        for (int[] screen : new int[][]{{2608,1200},{2560,1200},{2400,1080},{2141,1063},{1920,1080},{1280,720},{1080,2400},{800,480}}) {
            for (int[] frame : new int[][]{{960,640},{1024,768},{1280,720},{800,480}}) {
                area.fit(screen[0],screen[1],frame[0],frame[1]);
                assert area.width <= screen[0] && area.height <= screen[1];
                assert !area.contains(area.left-1,area.top) && !area.contains(area.left,area.top-1);
                assert !area.contains(area.left+area.width,area.top) && !area.contains(area.left,area.top+area.height);
                for (int row = 0; row < frame[1]; row++) {
                    float vertical = area.top + (row + 0.5f) * area.height / frame[1];
                    for (int col = 0; col < frame[0]; col++) {
                        float horizontal = area.left + (col + 0.5f) * area.width / frame[0];
                        assert area.contains(horizontal,vertical);
                        assert area.horizontal(horizontal) == col && area.vertical(vertical) == row;
                        checks++;
                    }
                }
                assert area.horizontal(-300) == 0 && area.vertical(3000) == frame[1]-1;
            }
        }
        System.out.println("Round trips checked: " + checks);
    }
}
