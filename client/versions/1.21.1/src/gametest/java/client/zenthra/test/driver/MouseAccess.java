package client.zenthra.test.driver;

public interface MouseAccess {
	void test$move(long window, double x, double y);

	void test$press(long window, int button, int action, int modifiers);

	void test$scroll(long window, double x, double y);
}
