package be.milan.coindetect;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;
import androidx.viewpager2.widget.ViewPager2;
import androidx.fragment.app.Fragment;
import androidx.viewpager2.adapter.FragmentStateAdapter;

import be.milan.coindetect.fragment.CoinInfoFragment;
import be.milan.coindetect.fragment.DetectionFragment;
import be.milan.coindetect.fragment.MultiPhotoTestFragment;

public class MainActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_main);

        ViewPager2 viewPager = findViewById(R.id.viewPager);

        viewPager.setAdapter(new FragmentStateAdapter(this) {

            @Override
            public int getItemCount() {
                return 3;
            }

            @Override
            public Fragment createFragment(int position) {
                if (position == 0) {
                    return new DetectionFragment();
                }
                if (position == 1) {
                    return new CoinInfoFragment();
                }
                return new MultiPhotoTestFragment();
            }
        });

        viewPager.setOrientation(
                ViewPager2.ORIENTATION_HORIZONTAL
        );

        // Houd beide pagina's beschikbaar.
        viewPager.setOffscreenPageLimit(2);
    }
}