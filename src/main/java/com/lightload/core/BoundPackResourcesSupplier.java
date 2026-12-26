package com.lightload.core;

import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.repository.Pack;
import net.neoforged.neoforgespi.language.IModFileInfo;
import net.neoforged.neoforgespi.locating.IModFile;

public final class BoundPackResourcesSupplier implements Pack.ResourcesSupplier {
    private final Pack.ResourcesSupplier delegate;
    private final IModFileInfo modFileInfo;

    public BoundPackResourcesSupplier(Pack.ResourcesSupplier delegate, IModFileInfo modFileInfo) {
        this.delegate = delegate;
        this.modFileInfo = modFileInfo;
    }

    @Override
    public PackResources openPrimary(PackLocationInfo locationInfo) {
        PackResources resources = delegate.openPrimary(locationInfo);
        if (resources instanceof ModFileBackedResourcePack && modFileInfo != null) {
            IModFile modFile = modFileInfo.getFile();
            ((ModFileBackedResourcePack) resources).lightload$bindModFile(modFile);
        }
        return resources;
    }

    @Override
    public PackResources openFull(PackLocationInfo locationInfo, Pack.Metadata metadata) {
        PackResources resources = delegate.openFull(locationInfo, metadata);
        if (resources instanceof ModFileBackedResourcePack && modFileInfo != null) {
            IModFile modFile = modFileInfo.getFile();
            ((ModFileBackedResourcePack) resources).lightload$bindModFile(modFile);
        }
        return resources;
    }

    public IModFileInfo getModFileInfo() {
        return modFileInfo;
    }
}
