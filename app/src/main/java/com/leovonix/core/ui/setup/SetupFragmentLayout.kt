package com.leovonix.core.ui.setup

import android.view.View
import android.widget.AbsListView
import android.widget.ArrayAdapter
import androidx.core.content.edit
import androidx.navigation.fragment.findNavController
import androidx.preference.PreferenceManager
import com.leovonix.core.LeoApp.Companion.setKey
import com.leovonix.core.utils.AppContextUtils.setDefaultFocus
import com.leovonix.core.R
import com.leovonix.core.databinding.FragmentSetupLayoutBinding
import com.leovonix.core.mvvm.safe
import com.leovonix.core.ui.BaseFragment
import com.leovonix.core.utils.UIHelper.fixSystemBarsPadding

class SetupFragmentLayout : BaseFragment<FragmentSetupLayoutBinding>(
    BaseFragment.BindingCreator.Inflate(FragmentSetupLayoutBinding::inflate)
) {

    override fun fixLayout(view: View) {
        fixSystemBarsPadding(view)
    }

    override fun onBindingCreated(binding: FragmentSetupLayoutBinding) {
        safe {
            val ctx = context ?: return@safe

            val settingsManager = PreferenceManager.getDefaultSharedPreferences(ctx)

            val prefNames = resources.getStringArray(R.array.app_layout)
            val prefValues = resources.getIntArray(R.array.app_layout_values)

            val currentLayout =
                settingsManager.getInt(getString(R.string.app_layout_key), -1)

            val arrayAdapter =
                ArrayAdapter<String>(ctx, R.layout.sort_bottom_single_choice)

            arrayAdapter.addAll(prefNames.toList())
            ctx.setDefaultFocus(binding.nextBtt)
            binding.apply {
                listview1.visibility = View.VISIBLE
                listview1.adapter = arrayAdapter
                listview1.choiceMode = AbsListView.CHOICE_MODE_SINGLE
                listview1.setItemChecked(
                    prefValues.indexOf(currentLayout), true
                )

                listview1.setOnItemClickListener { _, _, position, _ ->
                    settingsManager.edit {
                        putInt(getString(R.string.app_layout_key), prefValues[position])
                    }
                }

                nextBtt.setOnClickListener {
                    if (findNavController().currentDestination?.id == R.id.navigation_setup_layout) {
                        setKey(HAS_DONE_SETUP_KEY, true)
                        findNavController().navigate(R.id.navigation_home)
                    }
                }

                prevBtt.setOnClickListener {
                    if (findNavController().currentDestination?.id == R.id.navigation_setup_layout) {
                        findNavController().popBackStack()
                    }
                }
            }
        }
    }
}
