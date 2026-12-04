package com.example.workspacev3;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.os.Bundle;
import android.util.Log;

import com.example.workspacev3.database.BookingWorkflowSmokeTest;
import com.example.workspacev3.database.DatabaseSmokeTest;

import java.util.function.Function;

/** Runs only the two isolated SQLite suites under the existing instrumentation name. */
public final class LayoutSmokeRunner extends Instrumentation {
    private static final int SUITE_COUNT = 2;
    private static final int STATUS_STARTED = 1;
    private static final int STATUS_PASSED = 0;
    private static final int STATUS_FAILED = -2;

    @Override
    public void onCreate(Bundle arguments) {
        super.onCreate(arguments);
        start();
    }

    @Override
    public void onStart() {
        Context context = getTargetContext();
        StringBuilder report = new StringBuilder("\nWorkspace V5.0 | SQLite regression\n");
        boolean foundationPassed = runSuite(context, DatabaseSmokeTest.class,
                DatabaseSmokeTest::run, 1, report);
        boolean workflowPassed = runSuite(context, BookingWorkflowSmokeTest.class,
                BookingWorkflowSmokeTest::run, 2, report);

        int passed = (foundationPassed ? 1 : 0) + (workflowPassed ? 1 : 0);
        boolean allPassed = passed == SUITE_COUNT;
        report.append(allPassed ? "\nPASS: " : "\nFAIL: ")
                .append(passed).append('/').append(SUITE_COUNT)
                .append(" SQLite regression suites passed.\n");

        Bundle result = new Bundle();
        result.putString("stream", report.toString());
        finish(allPassed ? Activity.RESULT_OK : Activity.RESULT_CANCELED, result);
    }

    private boolean runSuite(Context context, Class<?> suite, Function<Context, String> run,
                             int index, StringBuilder report) {
        Bundle status = new Bundle();
        status.putString("id", "WorkspaceSQLiteRegression");
        status.putString("class", suite.getName());
        status.putString("test", "run");
        status.putInt("current", index);
        status.putInt("numtests", SUITE_COUNT);
        status.putString("stream", "");
        sendStatus(STATUS_STARTED, status);

        report.append('\n').append(suite.getSimpleName()).append('\n');
        try {
            report.append(run.apply(context));
            sendStatus(STATUS_PASSED, status);
            return true;
        } catch (RuntimeException | AssertionError failure) {
            String stack = Log.getStackTraceString(failure);
            status.putString("stack", stack);
            sendStatus(STATUS_FAILED, status);
            report.append("FAIL | ").append(stack).append('\n');
            return false;
        }
    }
}
