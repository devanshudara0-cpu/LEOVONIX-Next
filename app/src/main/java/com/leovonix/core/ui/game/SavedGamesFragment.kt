package com.leovonix.core.ui.game

import android.os.Bundle
import android.view.View
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.GridLayoutManager
import com.leovonix.core.R
import com.leovonix.core.databinding.FragmentSavedGamesBinding
import com.leovonix.core.ui.BaseFragment
import com.leovonix.core.ui.settings.Globals.isLandscape
import com.leovonix.core.ui.settings.Globals.isLayout
import com.leovonix.core.ui.settings.Globals.TV
import com.leovonix.core.ui.settings.Globals.EMULATOR
import com.leovonix.core.utils.UIHelper.fixSystemBarsPadding

class SavedGamesFragment : BaseFragment<FragmentSavedGamesBinding>(
    BaseFragment.BindingCreator.Inflate(FragmentSavedGamesBinding::inflate)
) {
    private lateinit var viewModel: GameViewModel
    private var gameAdapter: GameAdapter? = null

    override fun fixLayout(view: View) {
        fixSystemBarsPadding(
            view,
            padBottom = isLandscape(),
            padLeft = isLayout(TV or EMULATOR)
        )
    }

    override fun onBindingCreated(binding: FragmentSavedGamesBinding) {
        viewModel = ViewModelProvider(requireActivity())[GameViewModel::class.java]

        binding.btnBack.setOnClickListener {
            findNavController().popBackStack()
        }

        val spanCount = if (isLayout(TV or EMULATOR)) 4 else 2
        
        gameAdapter = GameAdapter({ game ->
            context?.let { ctx ->
                GameDetailDialogHelper.showGameDetailsDialog(ctx, game, viewModel, findNavController())
            }
        }, { game ->
            viewModel.toggleFavorite(game)
        }, forceNormal = true, showFooter = false)

        binding.savedGamesRecyclerView.apply {
            layoutManager = GridLayoutManager(requireContext(), spanCount)
            adapter = gameAdapter
        }

        viewModel.savedGames.observe(viewLifecycleOwner) { games ->
            if (games.isEmpty()) {
                binding.emptySavedLayout.visibility = View.VISIBLE
                binding.savedGamesRecyclerView.visibility = View.GONE
            } else {
                binding.emptySavedLayout.visibility = View.GONE
                binding.savedGamesRecyclerView.visibility = View.VISIBLE
                gameAdapter?.updateList(games)
            }
        }
    }
}
