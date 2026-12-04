package com.example.workspacev3;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import com.example.workspacev3.util.AppExecutors;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Result screen reads SQLite on the worker. Generated with assistance from OpenAI ChatGPT. */
public final class BookingResultActivity extends Activity {
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_booking_result);
        AmbientBackground.apply(this);
        final String email = getIntent().getStringExtra("email");
        final String id = getIntent().getStringExtra("bookingId");
        final boolean remote = getIntent().getBooleanExtra("remote",false);
        TextView title=findViewById(R.id.result_title), summary=findViewById(R.id.result_summary);
        title.setText("Loading booking...");
        summary.setText("Checking local booking data.");
        findViewById(R.id.result_card).setVisibility(View.GONE);
        findViewById(R.id.result_icon).setVisibility(View.GONE);
        TextView bookings=findViewById(R.id.result_bookings), home=findViewById(R.id.result_home);
        bookings.setText("View Bookings");
        bookings.setOnClickListener(v->{setResult(RESULT_OK);finish();});
        home.setOnClickListener(v->{setResult(RESULT_FIRST_USER);finish();});
        GlassMotion.bind(bookings);GlassMotion.bind(home);
        AppExecutors.database(() -> {
            try {
                SqliteWorkspaceStore store = new SqliteWorkspaceStore(getApplicationContext(),email,"",remote);
                BookingStore.Booking booking = store.booking(id);
                boolean manager = store.isManager();
                AppExecutors.main(() -> { if (!isFinishing() && !isDestroyed()) showResult(booking, manager, email); });
            } catch (RuntimeException failure) {
                AppExecutors.main(() -> { if (!isFinishing() && !isDestroyed()) showResult(null, false, email); });
            }
        });
    }

    private void showResult(BookingStore.Booking booking, boolean manager, String email) {
        TextView title=findViewById(R.id.result_title), summary=findViewById(R.id.result_summary), status=findViewById(R.id.result_status);
        TextView room=findViewById(R.id.result_room), date=findViewById(R.id.result_date), time=findViewById(R.id.result_time);
        ImageView icon=findViewById(R.id.result_icon);
        TextView bookings=findViewById(R.id.result_bookings);
        bookings.setText(manager?"Manage Bookings":"View My Bookings");
        if(booking==null || email==null || (!manager && !booking.ownerEmail.equalsIgnoreCase(email))){
            title.setText("Booking unavailable"); summary.setText("Open your bookings to check the current status.");
            return;
        }
        findViewById(R.id.result_card).setVisibility(View.VISIBLE);
        icon.setVisibility(View.VISIBLE);
        boolean confirmed="CONFIRMED".equals(booking.status), pending="PENDING".equals(booking.status);
        int color=confirmed?0xFFA5E3BB:pending?0xFFF2CF87:0xFFC9CDD2;
        String label=confirmed?"Booking Confirmed":pending?"Pending Approval":booking.status;
        title.setText(label);status.setText(label);status.setTextColor(color);
        summary.setText(confirmed?"Your room is reserved.":pending?"Awaiting manager approval. Your room is held.":"Check your booking status.");
        icon.setImageResource(confirmed?R.drawable.ic_result_check:R.drawable.ic_result_pending);icon.setColorFilter(color);
        room.setText(booking.room);date.setText(booking.date.format(DateTimeFormatter.ofPattern("EEE, d MMM yyyy",Locale.ENGLISH)));
        time.setText(booking.start+" – "+booking.end);
    }
}
