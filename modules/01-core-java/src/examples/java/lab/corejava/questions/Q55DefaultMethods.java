package lab.corejava.questions;

public final class Q55DefaultMethods {
    private Q55DefaultMethods() {}

    public static void main(String[] args) throws Exception {
        var value = new Combined();
        System.out.println(value.label()); // "left+right"
        if (!value.label().equals("left+right")) throw new AssertionError();
    }

    private interface Left {
        default String label() {
            return prefix() + "left";
        }

        private String prefix() {
            return "";
        }

        static String kind() {
            return "contract";
        }
    }

    private interface Right {
        default String label() {
            return "right";
        }
    }

    private static final class Combined implements Left, Right {
        @Override
        public String label() {
            return Left.super.label() + "+" + Right.super.label();
        }
    }
}
